import smtplib
from email.mime.text import MIMEText
from email.mime.multipart import MIMEMultipart
from app.config import settings


def send_verification_email(to_email: str, code: str) -> None:
    if not settings.SMTP_HOST or not settings.SMTP_USER:
        return

    msg = MIMEMultipart("alternative")
    msg["Subject"] = "API Tool - Email Verification Code"
    msg["From"] = settings.SMTP_FROM_EMAIL or settings.SMTP_USER
    msg["To"] = to_email

    text = f"Your verification code is: {code}\n\nThis code will expire in 10 minutes."
    html = f"""\
    <html>
      <body>
        <h2>API Tool Verification</h2>
        <p>Your verification code is:</p>
        <h1 style="letter-spacing: 8px; font-size: 32px; color: #2563eb;">{code}</h1>
        <p>This code will expire in <strong>10 minutes</strong>.</p>
        <p style="color: #666; font-size: 12px;">If you did not request this, please ignore this email.</p>
      </body>
    </html>
    """
    msg.attach(MIMEText(text, "plain"))
    msg.attach(MIMEText(html, "html"))

    with smtplib.SMTP(settings.SMTP_HOST, settings.SMTP_PORT) as server:
        server.starttls()
        server.login(settings.SMTP_USER, settings.SMTP_PASSWORD)
        server.sendmail(settings.SMTP_FROM_EMAIL or settings.SMTP_USER, to_email, msg.as_string())
