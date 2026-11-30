# Incubify

Incubify is a startup incubation platform with three local development services:

- **Frontend** — React and Vite (`http://localhost:5173`)
- **Backend** — Spring Boot and PostgreSQL (`http://localhost:8080`)
- **ML service** — FastAPI recommendation API (`http://localhost:8000`)

The ML service currently runs independently; the backend is not configured to
call it.

## Prerequisites

- Windows 10/11 with PowerShell
- Python 3.13
- Node.js 20
- Java 17
- PostgreSQL (for the backend)

## Run the application

Open each PowerShell terminal at the repository root. Start the services in
separate terminals and leave each terminal open.

### 1. Start the ML service

Create and activate the root virtual environment if it does not exist, then
install the service dependencies:

```powershell
if (-not (Test-Path .\venv\Scripts\python.exe)) { python -m venv .\venv }
.\venv\Scripts\Activate.ps1
python -m pip install -r .\ml_service\requirements.txt
```

The repository includes `ml_service\dataset.csv` with 500 rows. To regenerate it
from the repository root:

```powershell
python .\ml_service\generate_dataset.py
```

Start the API:

```powershell
cd .\ml_service
python -m uvicorn main:app --host 127.0.0.1 --port 8000
```

On this Windows setup, Application Control blocks Pydantic's compiled `.pyd`
extension. If the command reports `An Application Control policy has blocked
this file`, run this fallback from the same `ml_service` directory:

```powershell
..\venv\Scripts\python.exe -c "import sys, importlib.machinery as m; sys.path_hooks[:] = [m.FileFinder.path_hook((m.SourceFileLoader,m.SOURCE_SUFFIXES),(m.ExtensionFileLoader,m.EXTENSION_SUFFIXES),(m.SourcelessFileLoader,m.BYTECODE_SUFFIXES))]; sys.path_importer_cache.clear(); import uvicorn; uvicorn.run('main:app', host='127.0.0.1', port=8000)"
```

The fallback prefers Python source modules; it does not disable or change the
Windows policy. Open the API documentation at <http://localhost:8000/docs>.

To check the API, use a second PowerShell terminal opened at the repository root:

```powershell
cd .\ml_service
Invoke-RestMethod http://localhost:8000/health
Invoke-RestMethod -Method Post http://localhost:8000/train `
  -ContentType 'application/json' `
  -Body (Get-Content .\train_payload.json -Raw)
Invoke-RestMethod -Method Post http://localhost:8000/api/recommendations `
  -ContentType 'application/json' `
  -Body '{"user_id":1,"category":"tech","limit":5}'
```

The `/train` endpoint loads `dataset.csv`; its JSON body is accepted but not used
as the training data.

### 2. Configure and start the backend

Start PostgreSQL and create/configure the database. If you do not already have a
local backend environment file, copy the example:

```powershell
if (-not (Test-Path .\backend\.env)) { Copy-Item .\backend\.env.example .\backend\.env }
```

Set the database connection, JWT secret, and any local admin credentials in
`backend\.env`. Keep real credentials out of Git; `.env` files are ignored.

In another terminal opened at the repository root:

```powershell
cd .\backend
.\mvnw.cmd test
.\mvnw.cmd spring-boot:run
```

The backend listens on <http://localhost:8080>.

### 3. Start the frontend

In another terminal opened at the repository root:

```powershell
cd .\frontend
npm install
npm run dev
```

Open <http://localhost:5173>. Use `localhost` (not `127.0.0.1`) so the frontend
origin matches the backend's default CORS configuration.

## Stop the services

Press `Ctrl+C` in each service terminal. Deactivate the Python environment with
`deactivate`.
