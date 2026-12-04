# Lists

Lists is a local-only foundation for a shared list app. Family members sign in with individual accounts, and the React page can request a read-only Radicale connection check. List management is not implemented yet.

## Prerequisites

- Windows, Java 25, and Node.js compatible with Vite 8 (Node 20.19+ or 22.12+). `JAVA_HOME` must point to the Java 25 JDK directory.
- Python with Radicale installed, or an existing Radicale server. Maven is downloaded by the included Maven wrapper.

## Create accounts

The app's accounts are separate from the Radicale account. Stop the backend before creating or resetting accounts: this avoids concurrent administration and invalidates existing sessions on restart.

From `backend`, set `JAVA_HOME` as shown below, build the executable JAR, and create the first administrator:

```powershell
Set-Location 'C:\Users\jerem\OneDrive\git\lists\backend'
$env:JAVA_HOME = 'C:\Program Files\Eclipse Adoptium\jdk-25.0.5.8-hotspot'
.\mvnw.cmd package
& "$env:JAVA_HOME\bin\java.exe" -jar .\target\lists-0.0.1-SNAPSHOT.jar accounts create-admin
```

Adjust the folder paths if your installation differs. Use an interactive PowerShell terminal. The command prompts for a username and password without displaying the password, then asks you to confirm it. Usernames are case-insensitive, start with a letter or number, and may contain letters, numbers, dots, underscores, and hyphens (up to 64 characters). Passwords must contain at least 12 characters and no more than 72 UTF-8 bytes.

To create another family account or reset an existing password, run the same JAR from `backend`:

```powershell
Set-Location 'C:\Users\jerem\OneDrive\git\lists\backend'
& "$env:JAVA_HOME\bin\java.exe" -jar .\target\lists-0.0.1-SNAPSHOT.jar accounts create-user
& "$env:JAVA_HOME\bin\java.exe" -jar .\target\lists-0.0.1-SNAPSHOT.jar accounts reset-password
```

Run only the command you need. The first administrator can be created only while the account database is empty. Account administration is local-only; there is no public registration or admin interface.

## Start locally

### VS Code

When the parent `git` folder is open in VS Code, start **Radicale (local, no authentication)** separately, then choose **Lists (backend and frontend)** to start both Lists services, or choose either service individually. The Radicale launcher uses `python` on your PATH and stores collections under `%USERPROFILE%\radicale\collections`. It listens only on `127.0.0.1:5232` and disables Radicale authentication: any local process can access its data. Do not expose it to the network. A successful connection check in this mode does not verify a password.

VS Code prompts for the Radicale password when starting the backend; the password is not stored in the launch configuration. The backend currently requires a nonempty password for its connection check, even when Radicale authentication is disabled. The frontend uses `http://127.0.0.1:5174/`.

Install the frontend dependencies first with `npm.cmd install` from `frontend`. Stop any manually started instances before launching the same services in VS Code to avoid port conflicts. Use the stop controls in Run and Debug to stop the launched services.

### PowerShell

Set `JAVA_HOME` to your JDK directory if it is not already set, then start the backend from the `backend` directory:

```powershell
$env:JAVA_HOME = 'C:\Program Files\Eclipse Adoptium\jdk-25.0.5.8-hotspot'
Set-Location 'C:\Users\jerem\OneDrive\git\lists\backend'
.\mvnw.cmd spring-boot:run
```

Adjust the JDK path if your installation differs. Setting `JAVA_HOME` this way affects only that PowerShell session.

In another PowerShell window, start the frontend from the `frontend` directory:

```powershell
Set-Location 'C:\Users\jerem\OneDrive\git\lists\frontend'
npm.cmd install
npm.cmd run dev
```

Open the localhost URL printed by Vite. Its development proxy forwards `/api` requests to the backend on port 8080. Sign in with an app account created above. Both servers listen only on localhost; HTTPS and access from other devices have not been configured, so do not expose them to the network.

The backend defaults to `http://localhost:5232/` and user `jcook1` for Radicale. To check the authenticated connection, start the backend in a PowerShell session after obtaining the password securely:

```powershell
$securePassword = Read-Host 'Radicale password' -AsSecureString
$credential = [System.Management.Automation.PSCredential]::new('jcook1', $securePassword)
$env:RADICALE_PASSWORD = $credential.GetNetworkCredential().Password
$env:JAVA_HOME = 'C:\Program Files\Eclipse Adoptium\jdk-25.0.5.8-hotspot'
Set-Location 'C:\Users\jerem\OneDrive\git\lists\backend'
.\mvnw.cmd spring-boot:run
```

The check uses a read-only `PROPFIND` request and does not create or modify any collections. When finished, stop the backend and clear the password from that PowerShell session with `Remove-Item Env:\RADICALE_PASSWORD` and `Remove-Variable credential, securePassword`. Never commit credentials or paste them into the terminal command line.

Optional environment variables: `RADICALE_URL`, `RADICALE_USERNAME`, `RADICALE_PASSWORD`, `LISTS_DB_URL`, and `LISTS_PORT`. If changing `LISTS_PORT`, also update the frontend development proxy in `vite.config.ts`. Use HTTPS for Radicale connections outside the local machine; HTTP Basic credentials are not encrypted over HTTP.

## Data and backups

By default, SQLite creates `lists.db` in the backend process's working directory. `LISTS_DB_URL` may provide another SQLite JDBC URL; use the same setting for the app and account administration. SQL migrations belong in `backend/src/main/resources/db/migration`. Image storage will be implemented in phase 4.

Before upgrading or moving the app, stop the backend and Radicale and back up the SQLite database and Radicale's configured data directory. Once images are implemented, include their storage directory in the same backup. Keep backups private; they contain personal data. Confirm your Radicale storage location and backup procedure from your server's configuration before relying on this procedure. A restore should use matching copies of all data.

## Checks

From `backend`, run `.\mvnw.cmd test`. From `frontend`, run `npm.cmd run build`. The backend tests use isolated SQLite databases and a local mock Radicale server; they do not modify your database or the real Radicale server.
