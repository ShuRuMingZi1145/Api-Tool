import os
from pathlib import Path
from contextlib import asynccontextmanager

from fastapi import FastAPI, Request
from fastapi.responses import RedirectResponse
from fastapi.staticfiles import StaticFiles
from fastapi.templating import Jinja2Templates

from app.config import settings, DATA_DIR
from app.database import init_db
from app.routers import auth as auth_router, user as user_router, admin as admin_router, conversations as conv_router
from app.auth import _promote_router

BASE_DIR = Path(__file__).resolve().parent

@asynccontextmanager
async def lifespan(app: FastAPI):
    os.makedirs(DATA_DIR, exist_ok=True)
    await init_db()
    yield

app = FastAPI(title="API Tool Server", version="1.0.0", lifespan=lifespan)

# Mount static files
static_dir = BASE_DIR / "static"
static_dir.mkdir(exist_ok=True)
app.mount("/static", StaticFiles(directory=str(static_dir)), name="static")

# Templates
templates = Jinja2Templates(directory=str(BASE_DIR / "templates"))

# API routers
app.include_router(auth_router.router)
app.include_router(user_router.router)
app.include_router(admin_router.router)
app.include_router(conv_router.router)
app.include_router(_promote_router)

# WebUI routes
@app.get("/")
async def root():
    return RedirectResponse(url="/web/login")

@app.get("/web/login")
async def login_page(request: Request):
    return templates.TemplateResponse("login.html", {"request": request})

@app.get("/web/register")
async def register_page(request: Request):
    return templates.TemplateResponse("register.html", {"request": request})

@app.get("/web/dashboard")
async def dashboard_page(request: Request):
    return templates.TemplateResponse("dashboard.html", {"request": request})

@app.get("/web/users")
async def users_page(request: Request):
    return templates.TemplateResponse("users.html", {"request": request})

# Health check
@app.get("/health")
async def health():
    return {"status": "ok", "version": "1.0.0"}
