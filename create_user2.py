import paramiko

HOST = "192.168.31.67"
PASS = "HLA20121105hla"
PWD = "apitool2024"

ssh = paramiko.SSHClient()
ssh.set_missing_host_key_policy(paramiko.AutoAddPolicy())
ssh.connect(HOST, 22, "shurumingzi", PASS)

def sudo(cmd):
    stdin, stdout, stderr = ssh.exec_command("echo '" + PASS + "' | sudo -S -p '' bash -c \"" + cmd.replace('"', '\\"') + '"')
    ec = stdout.channel.recv_exit_status()
    return ec, stdout.read().decode() + stderr.read().decode()

# First dump all users
script = """import asyncio,sys; sys.path.insert(0,'/app')
from app.database import async_session,init_db
from app.models import User
async def main():
    await init_db()
    async with async_session() as s:
        users = (await s.execute(__import__('sqlalchemy').select(User))).scalars().all()
        for u in users:
            print(f"id={u.id} email={u.email} phone={u.phone_number} username={u.username} is_active={u.is_active} is_admin={u.is_admin}")
        print(f"Total: {len(users)}")
asyncio.run(main())
"""
sftp = ssh.open_sftp()
with sftp.open("/tmp/list_users.py", "w") as f:
    f.write(script)
sftp.close()
sudo("docker cp /tmp/list_users.py apitool-server:/tmp/")
ec, out = sudo("docker exec apitool-server python3 /tmp/list_users.py 2>&1")
print("Before update:", out)

# Now update the user's password and admin status
script2 = """import asyncio,sys; sys.path.insert(0,'/app')
from app.database import async_session,init_db
from app.models import User
from app.auth import hash_password
async def main():
    await init_db()
    async with async_session() as s:
        user = (await s.execute(__import__('sqlalchemy').select(User).where(User.email == '3859282287@qq.com'))).scalar_one_or_none()
        if user:
            user.is_admin = True
            user.hashed_password = hash_password('""" + PWD + """')
            await s.commit()
            print(f"Updated id={user.id} {user.email} admin={user.is_admin}")
        else:
            print("User not found, creating...")
            u = User(email='3859282287@qq.com', username='3859282287', hashed_password=hash_password('""" + PWD + """'), is_admin=True, is_active=True)
            s.add(u)
            await s.commit()
            print(f"Created id={u.id} {u.email} admin={u.is_admin}")
asyncio.run(main())
"""
sftp = ssh.open_sftp()
with sftp.open("/tmp/update_user.py", "w") as f:
    f.write(script2)
sftp.close()
sudo("docker cp /tmp/update_user.py apitool-server:/tmp/")
ec, out = sudo("docker exec apitool-server python3 /tmp/update_user.py 2>&1")
print("After update:", out)

ssh.close()
