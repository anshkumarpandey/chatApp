# Chat Application

A Java chat application using **Socket programming**, **Swing GUI**, **JDBC + MySQL**, **password-based authentication**, and **full audit logging**.

## Features

- Multi-client TCP socket server (port 5000)
- Swing login/register UI with password fields
- Passwords stored as salted SHA-256 hashes (never plain text)
- Messages persisted in MySQL
- Audit log for: registration, login success/failure, logout, joins/leaves, messages, connections, server start/stop
- Optional audit log viewer (`AuditLogFrame`)

## Prerequisites

- Java 17+
- MySQL 8+
- MySQL JDBC driver (included in `lib/mysql-connector-j-9.1.0.jar`)

## Database Setup

1. Start MySQL and create the database:

```bash
mysql -u root -p < src/com/chatapp/db/schema.sql
```

2. Configure credentials (defaults: `root` / `root`):

```bash
export CHAT_DB_URL="jdbc:mysql://localhost:3306/chat_app?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC"
export CHAT_DB_USER="root"
export CHAT_DB_PASSWORD="your_password"
```

3. Create a demo user (`admin` / `admin123`):

```bash
./chat.sh setup
```

## Quick start (single script)

Everything uses **`chat.sh`** — firewall and port forwarding open when the server starts, and close when it stops.

**Host (your PC):**
```bash
chmod +x chat.sh
./chat.sh              # server + firewall + port forward (auto cleanup on exit)
./chat.sh both         # server + local client on same PC
```

**Friend (remote):**
```bash
./chat.sh client YOUR_PUBLIC_IP
```

| Command | What it does |
|---------|----------------|
| `./chat.sh` | Start server, open firewall + UPnP port forward |
| `./chat.sh client` | Open client (enter IP in UI) |
| `./chat.sh client 203.0.113.45` | Connect to remote server |

When the server window closes or you press Ctrl+C, the script **removes** the firewall rule and UPnP port forward it added.

> Install UPnP helper for automatic router forwarding: `sudo apt install miniupnpc`

## IntelliJ IDEA

1. Open the `ChatApplication` project
2. The MySQL driver is configured in `ChatApplication.iml`
3. Run `com.chatapp.server.ChatServer` then `com.chatapp.client.ChatClientApp`

## Project Structure

```
src/com/chatapp/
  config/       Database connection settings
  db/           JDBC manager, schema, setup utility
  model/        User, ChatMessage, AuditLog
  dao/          UserDAO, MessageDAO, AuditDAO
  security/     Password hashing
  protocol/     Socket message format
  server/       ChatServer, ClientHandler
  client/       Swing UI + socket client
```

## Socket Protocol

Line-based messages separated by `|`:

| Command | Example |
|---------|---------|
| Login | `AUTH\|username\|password` |
| Register | `REGISTER\|username\|password` |
| Chat | `CHAT\|Hello everyone` |
| Logout | `LOGOUT` |

Server responses include `AUTH_OK`, `MSG`, `HIST`, `JOIN`, `LEAVE`, `ONLINE`, `ERROR`.

## Audit Events

All events are written to `audit_logs` and printed on the server console:

- `USER_REGISTER`, `LOGIN_SUCCESS`, `LOGIN_FAILURE`, `LOGOUT`
- `USER_JOIN`, `USER_LEAVE`, `MESSAGE_SENT`
- `CONNECTION_OPEN`, `CONNECTION_CLOSE`, `SERVER_START`, `SERVER_STOP`

Passwords are **never** stored in audit logs.
