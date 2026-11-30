from fastapi import FastAPI
from fastapi.responses import HTMLResponse
from pydantic import BaseModel
from typing import List
from model import model

app = FastAPI()

@app.get("/", response_class=HTMLResponse)
async def root():
    return """<html><head><title>Incubify ML Service</title></head><body><h1>Incubify Recommendation Service</h1><p>Welcome! Use the <a href=\"/docs\">Swagger UI</a> to explore the API.</p></body></html>"""

class RecommendationRequest(BaseModel):
    user_id: int
    category: str | None = None
    limit: int = 5
    algorithm_type: str | None = "dummy"

class RecommendationResponse(BaseModel):
    recommendation_id: int
    recommendation_text: str
    score: float

# Health check
@app.get("/health")
async def health_check():
    return {"status": "ok"}

# Training endpoint – accept a list of arbitrary training records
@app.post("/train")
async def train_model(data: List[dict]):
    result = model.train(data)
    return result

# Recommendations endpoint – uses the dummy model
@app.post("/api/recommendations", response_model=List[RecommendationResponse])
async def get_recommendations(req: RecommendationRequest):
    recs = model.predict(
        user_id=req.user_id,
        category=req.category,
        limit=req.limit,
    )
    return [RecommendationResponse(**r) for r in recs]
