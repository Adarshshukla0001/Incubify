# ML Service – Quick Start Guide (Windows PowerShell)

This guide lets you get the **Incubify ML service** up and running with a single copy‑paste step. All commands are PowerShell‑compatible and assume you are in the `ml-service` folder:

```powershell
cd D:\incubify\incubify-phase3-update3\ml-service
```

---

## 1️⃣ Prerequisites (run once)

```powershell
# Create a virtual environment if you don't have one
python -m venv venv

# Activate it (PowerShell)
. .\venv\Scripts\Activate.ps1

# Install required packages
pip install fastapi uvicorn
```

> The `requirements.txt` is optional – the two packages above are all the service needs.

---

## 2️⃣ Start the FastAPI server

```powershell
# Activate the venv (if not already active)
. .\venv\Scripts\Activate.ps1

# Launch the server (keeps running in this window)
python -m uvicorn main:app --reload --host 0.0.0.0 --port 8000
```

Leave this window open. You should see:
```
INFO:     Uvicorn running on http://0.0.0.0:8000
```

---

## 3️⃣ Create the training payload (one‑liner)

```powershell
@'
[
  {"feature":"value1"},
  {"feature":"value2"}
]
'@ | Set-Content -Path .\train_payload.json -Encoding utf8
```

---

## 4️⃣ Train the model

```powershell
curl.exe -X POST http://localhost:8000/train `
    -H "Content-Type: application/json" `
    -d '@train_payload.json'
```

Expected response:
```json
{"status":"trained","records":2}
```

---

## 5️⃣ Verify health endpoint

```powershell
curl.exe http://localhost:8000/health
```

Response:
```json
{"status":"ok"}
```

---

## 6️⃣ Get dummy recommendations

```powershell
curl.exe -X POST http://localhost:8000/api/recommendations `
    -H "Content-Type: application/json" `
    -d '{"user_id":1,"category":"tech","limit":3}'
```

You will receive an array of three placeholder recommendation objects.

---

## 7️⃣ Stop the server

Press **Ctrl +C** in the PowerShell window where `uvicorn` is running.

---

## 8️⃣ Packaging (optional)

If you need to ship the whole project, the repository is already zipped as an artifact:
- [incubify-complete.zip](file:///C:/Users/shukl/.gemini/antigravity/brain/64e40f44-ec37-41b1-aae5-9f8b1ced0fdc/incubify-complete.zip)
- [incubify-complete.tar.gz](file:///C:/Users/shukl/.gemini/antigravity/brain/64e40f44-ec37-41b1-aae5-9f8b1ced0fdc/incubify-complete.tar.gz)

Extract the archive, navigate to `ml-service`, and follow the steps above.

---

**All set!** The ML service now supports:
- `GET /health`
- `POST /train` (accepts a JSON file payload)
- `POST /api/recommendations` (returns dummy data)

If you need anything else – e.g., wiring this service into the Spring‑Boot backend or extending the model – just let me know.
