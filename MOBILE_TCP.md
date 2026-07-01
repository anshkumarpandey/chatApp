# Mobile TCP Client — Fix "Socket Disconnected"

Use a plain **TCP Client** app (NOT SSL/TLS). Examples: "TCP Client", "Socket Tool", "Termux netcat".

## 1. Check network first

| Your phone on... | IP to enter |
|------------------|-------------|
| Same Wi-Fi as server PC | LAN IP e.g. `192.168.1.50` |
| Mobile data / other Wi-Fi | Public IP e.g. `203.0.113.45` |

- **Host field:** IP only (do NOT put `:5000` in the host box)
- **Port field:** `5000`
- **SSL/TLS:** OFF
- Server must be running: `./chat.sh` on your PC

## 2. Test connection

After Connect you should see:
```
WELCOME|ChatServer|Send AUTH|username|password to login
```

If you see "disconnected" immediately → TCP never reached the server (firewall / port forward / wrong IP).

Send this line (must end with newline / press Send):
```
PING
```
Server replies:
```
PONG
```

## 3. Login

```
AUTH|admin|admin123
```

Success:
```
AUTH_OK|1|admin
```

Then chat:
```
CHAT|Hello from my phone
```

## 4. If still disconnected

**On server PC:**
```bash
./chat.sh                    # starts server + opens firewall
sudo apt install miniupnpc   # auto port forward (optional)
```

**Check server is listening:**
```bash
ss -tlnp | grep 5000
```

**From phone browser:** you cannot test TCP in browser — use the TCP app only.

**Common mistakes:**
- Using LAN IP while on mobile data
- Port forwarding not set on router (for public IP)
- SSL enabled in the app
- Server not running or MySQL not connected
- Forgot newline after each command (use "Send with \\n" if the app has that option)

## 5. Protocol summary

| Send | Server replies |
|------|----------------|
| `PING` | `PONG` |
| `AUTH\|user\|pass` | `AUTH_OK\|...` or `AUTH_FAIL\|...` |
| `REGISTER\|user\|pass` | `REGISTER_OK\|...` |
| `CHAT\|message` | `MSG\|...` broadcast |
| `LOGOUT` | `LOGOUT_OK` |

Every line must end with a newline character.
