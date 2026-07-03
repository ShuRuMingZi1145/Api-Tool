import os
import json
import asyncio
from fastapi import APIRouter, Depends, HTTPException, status
from sqlalchemy.ext.asyncio import AsyncSession
from sqlalchemy import select

from app.database import get_db
from app.models import User
from app.auth import get_current_user
from app.schemas import SyncConversationsRequest, ConversationSchema, MessageResponse
from app.config import settings, DATA_DIR as BASE_DATA_DIR

router = APIRouter(prefix="/api/conversations", tags=["conversations"])

DATA_DIR = os.path.join(BASE_DATA_DIR, "conversations")

def _ensure_user_dir(user_id: int) -> str:
    path = os.path.join(DATA_DIR, str(user_id))
    os.makedirs(path, exist_ok=True)
    return path

def _conv_path(user_id: int, conv_id: str) -> str:
    return os.path.join(DATA_DIR, str(user_id), f"{conv_id}.json")

@router.get("")
async def list_conversations(current_user: User = Depends(get_current_user)):
    user_dir = os.path.join(DATA_DIR, str(current_user.id))
    if not os.path.isdir(user_dir):
        return []
    result = []
    for fname in os.listdir(user_dir):
        if fname.endswith(".json"):
            try:
                with open(os.path.join(user_dir, fname), "r", encoding="utf-8") as f:
                    data = json.load(f)
                    conv = {
                        "id": data.get("id", fname[:-5]),
                        "title": data.get("title", ""),
                        "createdAt": data.get("createdAt", 0),
                        "providerIndex": data.get("providerIndex", 0),
                    }
                    result.append(conv)
            except Exception:
                continue
    result.sort(key=lambda c: c["createdAt"], reverse=True)
    return result

@router.get("/{conv_id}")
async def get_conversation(conv_id: str, current_user: User = Depends(get_current_user)):
    path = _conv_path(current_user.id, conv_id)
    if not os.path.isfile(path):
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Conversation not found")
    try:
        with open(path, "r", encoding="utf-8") as f:
            return json.load(f)
    except Exception:
        raise HTTPException(status_code=status.HTTP_500_INTERNAL_SERVER_ERROR, detail="Failed to read conversation")

@router.post("/sync", response_model=MessageResponse)
async def sync_conversations(
    body: SyncConversationsRequest,
    current_user: User = Depends(get_current_user),
):
    user_dir = _ensure_user_dir(current_user.id)

    # Delete removed conversations
    incoming_ids = {c.id for c in body.conversations}
    for fname in os.listdir(user_dir):
        if fname.endswith(".json") and fname[:-5] not in incoming_ids:
            try:
                os.remove(os.path.join(user_dir, fname))
            except Exception:
                pass

    # Save each conversation
    for conv in body.conversations:
        path = _conv_path(current_user.id, conv.id)
        try:
            with open(path, "w", encoding="utf-8") as f:
                json.dump(conv.model_dump(), f, ensure_ascii=False, indent=2)
        except Exception:
            continue

    return {"message": f"Synced {len(body.conversations)} conversations"}

@router.delete("/{conv_id}", response_model=MessageResponse)
async def delete_conversation(conv_id: str, current_user: User = Depends(get_current_user)):
    path = _conv_path(current_user.id, conv_id)
    if os.path.isfile(path):
        try:
            os.remove(path)
        except Exception:
            raise HTTPException(status_code=status.HTTP_500_INTERNAL_SERVER_ERROR, detail="Failed to delete")
    return {"message": "Deleted"}
