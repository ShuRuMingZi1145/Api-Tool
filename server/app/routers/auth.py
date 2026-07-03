import random
import datetime
from fastapi import APIRouter, Depends, HTTPException, status, BackgroundTasks
from sqlalchemy.ext.asyncio import AsyncSession
from sqlalchemy import select, or_

from app.database import get_db
from app.models import User, VerificationCode
from app.schemas import (
    RegisterRequest, LoginRequest, TokenResponse, RefreshRequest,
    SendVerificationRequest, SendPhoneVerificationRequest, MessageResponse,
)
from app.auth import hash_password, verify_password, create_access_token, create_refresh_token, decode_token
from app.email_utils import send_verification_email
from app.wechat_utils import send_phone_verification
from app.config import settings

router = APIRouter(prefix="/api/auth", tags=["auth"])

@router.post("/send-verification", response_model=MessageResponse)
async def send_verification(
    body: SendVerificationRequest,
    background_tasks: BackgroundTasks,
    db: AsyncSession = Depends(get_db),
):
    existing = await db.execute(select(User).where(User.email == body.email))
    if existing.scalar_one_or_none():
        raise HTTPException(status_code=status.HTTP_409_CONFLICT, detail="Email already registered")

    # Invalidate old codes
    old = await db.execute(
        select(VerificationCode).where(
            VerificationCode.email == body.email,
            VerificationCode.used == False,
        )
    )
    for c in old.scalars():
        c.used = True

    code = f"{random.randint(100000, 999999)}"
    expires_at = datetime.datetime.now(datetime.timezone.utc) + datetime.timedelta(minutes=10)

    vc = VerificationCode(email=body.email, code=code, expires_at=expires_at)
    db.add(vc)
    await db.commit()

    if settings.SMTP_HOST:
        background_tasks.add_task(send_verification_email, body.email, code)
    return {"message": "Verification code sent"}

@router.post("/send-phone-verification", response_model=MessageResponse)
async def send_phone_verification_code(
    body: SendPhoneVerificationRequest,
    db: AsyncSession = Depends(get_db),
):
    if not settings.WECHAT_WORK_WEBHOOK:
        raise HTTPException(status_code=status.HTTP_400_BAD_REQUEST, detail="Phone verification not configured")

    phone = body.phone_number
    existing = await db.execute(select(User).where(User.phone_number == phone))
    if existing.scalar_one_or_none():
        raise HTTPException(status_code=status.HTTP_409_CONFLICT, detail="Phone already registered")

    old = await db.execute(
        select(VerificationCode).where(
            VerificationCode.email == phone,
            VerificationCode.used == False,
        )
    )
    for c in old.scalars():
        c.used = True

    code = f"{random.randint(100000, 999999)}"
    expires_at = datetime.datetime.now(datetime.timezone.utc) + datetime.timedelta(minutes=10)

    vc = VerificationCode(email=phone, code=code, expires_at=expires_at)
    db.add(vc)
    await db.commit()

    send_phone_verification(phone, code)
    return {"message": "Verification code sent"}

@router.post("/register", response_model=MessageResponse)
async def register(body: RegisterRequest, db: AsyncSession = Depends(get_db)):
    if not body.email and not body.phone_number:
        raise HTTPException(status_code=status.HTTP_400_BAD_REQUEST, detail="Email or phone number is required")

    filters = [User.username == body.username]
    if body.email:
        filters.append(User.email == body.email)
    if body.phone_number:
        filters.append(User.phone_number == body.phone_number)

    existing = await db.execute(select(User).where(or_(*filters)))
    if existing.scalar_one_or_none():
        raise HTTPException(status_code=status.HTTP_409_CONFLICT, detail="Email, phone, or username already exists")

    # Email/Phone registration: require verification code only if corresponding service is configured
    if body.email and not body.verification_code:
        if settings.SMTP_HOST:
            raise HTTPException(status_code=status.HTTP_400_BAD_REQUEST, detail="Verification code is required for email registration")
    if body.phone_number and not body.verification_code:
        if settings.WECHAT_WORK_WEBHOOK and not body.sim_verified:
            raise HTTPException(status_code=status.HTTP_400_BAD_REQUEST, detail="Verification code is required for phone registration")

    if body.verification_code:
        identifier = body.email or body.phone_number
        result = await db.execute(
            select(VerificationCode).where(
                VerificationCode.email == identifier,
                VerificationCode.code == body.verification_code,
                VerificationCode.used == False,
                VerificationCode.expires_at > datetime.datetime.now(datetime.timezone.utc),
            ).order_by(VerificationCode.created_at.desc()).limit(1)
        )
        vc = result.scalar_one_or_none()
        if not vc:
            raise HTTPException(status_code=status.HTTP_400_BAD_REQUEST, detail="Invalid or expired verification code")
        vc.used = True

    is_admin = body.email == settings.ADMIN_EMAIL if body.email else False

    user = User(
        email=body.email,
        phone_number=body.phone_number,
        username=body.username,
        hashed_password=hash_password(body.password),
        is_admin=is_admin,
    )
    db.add(user)
    await db.commit()
    return {"message": "Registration successful"}

@router.post("/login", response_model=TokenResponse)
async def login(body: LoginRequest, db: AsyncSession = Depends(get_db)):
    if not body.email and not body.phone_number:
        raise HTTPException(status_code=status.HTTP_400_BAD_REQUEST, detail="Email or phone number is required")

    filters = []
    if body.email:
        filters.append(User.email == body.email)
    if body.phone_number:
        filters.append(User.phone_number == body.phone_number)

    result = await db.execute(select(User).where(or_(*filters)))
    user = result.scalar_one_or_none()

    if user is None:
        raise HTTPException(status_code=status.HTTP_401_UNAUTHORIZED, detail="Invalid credentials")
    if body.sim_verified and body.phone_number:
        pass  # SIM-verified phone login, skip password check
    elif not verify_password(body.password, user.hashed_password):
        raise HTTPException(status_code=status.HTTP_401_UNAUTHORIZED, detail="Invalid credentials")
    if not user.is_active:
        raise HTTPException(status_code=status.HTTP_403_FORBIDDEN, detail="Account is disabled")

    return TokenResponse(
        access_token=create_access_token(user.id),
        refresh_token=create_refresh_token(user.id),
    )

@router.post("/refresh", response_model=TokenResponse)
async def refresh(body: RefreshRequest, db: AsyncSession = Depends(get_db)):
    payload = decode_token(body.refresh_token)
    if payload.get("type") != "refresh":
        raise HTTPException(status_code=status.HTTP_401_UNAUTHORIZED, detail="Invalid token type")

    user_id = int(payload["sub"])
    result = await db.execute(select(User).where(User.id == user_id))
    user = result.scalar_one_or_none()
    if user is None or not user.is_active:
        raise HTTPException(status_code=status.HTTP_401_UNAUTHORIZED, detail="User not found")

    return TokenResponse(
        access_token=create_access_token(user.id),
        refresh_token=create_refresh_token(user.id),
    )
