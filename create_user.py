import paramiko, uuid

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

script = """import asyncio,sys; sys.path.insert(0,'/app')
from app.database import async_session,init_db
from app.models import User
from app.auth import hash_password
async def main():
    await init_db()
    async with async_session() as s:
        u = User(email='3859282287@qq.com', username='3859282287', hashed_password=hash_password('""" + PWD + """'), is_admin=True, is_active=True)
        s.add(u)
        await s.commit()
        print(f'Created id={u.id} {u.email} admin={u.is_admin}')
asyncio.run(main())
"""
sftp = ssh.open_sftp()
with sftp.open("/tmp/create_user.py", "w") as f:
    f.write(script)
sftp.close()
sudo("docker cp /tmp/create_user.py apitool-server:/tmp/")
ec, out = sudo("docker exec apitool-server python3 /tmp/create_user.py 2>&1")
print(out)

ssh.close()
