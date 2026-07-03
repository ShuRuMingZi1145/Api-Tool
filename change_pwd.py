import paramiko

HOST = "192.168.31.67"
PASS = "HLA20121105hla"
NEW_PWD = "HLA20121105"

ssh = paramiko.SSHClient()
ssh.set_missing_host_key_policy(paramiko.AutoAddPolicy())
ssh.connect(HOST, 22, "shurumingzi", PASS)

def sudo(cmd):
    stdin, stdout, stderr = ssh.exec_command("echo '" + PASS + "' | sudo -S -p '' bash -c \"" + cmd.replace('"', '\\"') + '"')
    ec = stdout.channel.recv_exit_status()
    return ec, stdout.read().decode() + stderr.read().decode()

script = """import asyncio,sys; sys.path.insert(0,'/app')
from app.database import async_session
from app.models import User
from app.auth import hash_password
async def main():
    async with async_session() as s:
        u = (await s.execute(__import__('sqlalchemy').select(User).where(User.email == '3859282287@qq.com'))).scalar_one()
        u.hashed_password = hash_password('""" + NEW_PWD + """')
        await s.commit()
        print(f"Password updated for {u.email}")
asyncio.run(main())
"""
sftp = ssh.open_sftp()
with sftp.open("/tmp/chpwd.py", "w") as f:
    f.write(script)
sftp.close()
sudo("docker cp /tmp/chpwd.py apitool-server:/tmp/")
ec, out = sudo("docker exec apitool-server python3 /tmp/chpwd.py 2>&1")
print(out)

ssh.close()
