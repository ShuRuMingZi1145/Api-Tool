import json
import urllib.request
from app.config import settings


def send_phone_verification(phone: str, code: str) -> bool:
    if not settings.WECHAT_WORK_WEBHOOK:
        return False

    payload = {
        "msgtype": "markdown",
        "markdown": {
            "content": (
                f"## API Tool 手机验证码\n"
                f"**手机号**: {phone}\n"
                f"**验证码**: <font color=\"warning\">{code}</font>\n"
                f"**有效期**: 10 分钟\n"
                f"---\n"
                f"如果不是您本人操作，请忽略此消息。"
            )
        }
    }

    try:
        data = json.dumps(payload).encode("utf-8")
        req = urllib.request.Request(
            settings.WECHAT_WORK_WEBHOOK,
            data=data,
            headers={"Content-Type": "application/json"},
            method="POST",
        )
        resp = urllib.request.urlopen(req, timeout=10)
        result = json.loads(resp.read())
        return result.get("errcode") == 0
    except Exception:
        return False
