import datetime
import re
from pydantic import BaseModel, Field, field_validator

PHONE_PATTERN = re.compile(r"^\+?1?\d{7,15}$")
EMAIL_PATTERN = re.compile(r"^[a-zA-Z0-9_.+-]+@[a-zA-Z0-9-]+\.[a-zA-Z0-9-.]+$")

# --- Auth ---
class SendVerificationRequest(BaseModel):
    email: str = Field(..., min_length=5)

    @field_validator("email")
    @classmethod
    def validate_email(cls, v: str) -> str:
        if not EMAIL_PATTERN.match(v):
            raise ValueError("Invalid email format")
        return v

class SendPhoneVerificationRequest(BaseModel):
    phone_number: str = Field(..., min_length=7, max_length=15)

    @field_validator("phone_number")
    @classmethod
    def validate_phone(cls, v: str) -> str:
        if not PHONE_PATTERN.match(v):
            raise ValueError("Invalid phone number format")
        return v

class RegisterRequest(BaseModel):
    email: str | None = Field(None, min_length=5)
    phone_number: str | None = Field(None, min_length=7, max_length=15)
    username: str = Field(..., min_length=2, max_length=50, pattern=r"^[a-zA-Z0-9_]+$")
    password: str = Field(..., min_length=6)
    verification_code: str | None = Field(None, min_length=6, max_length=6)
    sim_verified: bool = False

    @field_validator("email")
    @classmethod
    def validate_email(cls, v: str | None) -> str | None:
        if v is not None and not EMAIL_PATTERN.match(v):
            raise ValueError("Invalid email format")
        return v

    @field_validator("phone_number")
    @classmethod
    def validate_phone(cls, v: str | None) -> str | None:
        if v is not None and not PHONE_PATTERN.match(v):
            raise ValueError("Invalid phone number format")
        return v

class LoginRequest(BaseModel):
    email: str | None = None
    phone_number: str | None = None
    password: str = ""
    sim_verified: bool = False

class TokenResponse(BaseModel):
    access_token: str
    refresh_token: str
    token_type: str = "bearer"

class RefreshRequest(BaseModel):
    refresh_token: str

# --- User ---
class UserResponse(BaseModel):
    id: int
    email: str | None
    phone_number: str | None
    username: str
    is_active: bool
    is_admin: bool
    created_at: datetime.datetime

    model_config = {"from_attributes": True}

class UpdateProfileRequest(BaseModel):
    username: str | None = Field(None, min_length=2, max_length=50, pattern=r"^[a-zA-Z0-9_]+$")

class ChangePasswordRequest(BaseModel):
    old_password: str
    new_password: str = Field(..., min_length=6)

# --- Admin ---
class AdminUpdateUserRequest(BaseModel):
    username: str | None = Field(None, min_length=2, max_length=50, pattern=r"^[a-zA-Z0-9_]+$")
    is_active: bool | None = None
    is_admin: bool | None = None

class UserListItem(BaseModel):
    id: int
    email: str | None
    phone_number: str | None
    username: str
    is_active: bool
    is_admin: bool
    created_at: datetime.datetime

    model_config = {"from_attributes": True}

# --- Conversations ---
class ChatMessageSchema(BaseModel):
    role: str
    content: str
    reasoningContent: str | None = None

class ConversationSchema(BaseModel):
    id: str
    title: str
    createdAt: int
    providerIndex: int = 0
    messages: list[ChatMessageSchema] = []

class SyncConversationsRequest(BaseModel):
    conversations: list[ConversationSchema]

# --- Generic ---
class MessageResponse(BaseModel):
    message: str
