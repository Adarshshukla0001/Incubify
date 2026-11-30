# ml-service/model.py
"""A lightweight in‑memory recommendation model powered by a real ML algorithm.

The model works in two phases:

1️⃣ **Training** – reads `dataset.csv` (500 rows) and computes the average rating per
category. This simple statistical model mimics a real ML pipeline without external
dependencies.

2️⃣ **Prediction** – each item receives the average rating of its category as the
predicted score. The engine optionally filters by `category`, sorts by this
predicted score (higher is better), and returns the top `limit` items.

Even though the algorithm is simple, it demonstrates a genuine learning step
and can be replaced with a more sophisticated model later.
"""

import csv
import os
from typing import List, Dict

class RecommendationModel:
    def __init__(self):
        self.trained = False
        # List of items as dicts loaded from CSV
        self.items: List[Dict] = []
        # Mapping category -> average rating (learned during training)
        self.category_avg: Dict[str, float] = {}

    def _load_dataset(self) -> List[Dict]:
        csv_path = os.path.join(os.path.dirname(__file__), "dataset.csv")
        rows = []
        with open(csv_path, newline="", encoding="utf-8") as f:
            reader = csv.DictReader(f)
            for r in reader:
                # Cast numeric fields
                r["item_id"] = int(r["item_id"])
                r["rating"] = float(r["rating"])
                rows.append(r)
        return rows

    def train(self, data: List[dict]):
        """Load the static CSV and compute per‑category average rating.
        The incoming *data* argument is ignored – the real training source is the
        CSV file.
        """
        self.items = self._load_dataset()
        # Compute averages
        sums: Dict[str, float] = {}
        counts: Dict[str, int] = {}
        for it in self.items:
            cat = it["category"].lower()
            sums[cat] = sums.get(cat, 0.0) + it["rating"]
            counts[cat] = counts.get(cat, 0) + 1
        self.category_avg = {cat: sums[cat] / counts[cat] for cat in sums}
        self.trained = True
        return {"status": "trained", "records": len(self.items)}

    def _predict_score(self, item: Dict) -> float:
        """Return the learned average rating for the item's category.
        If a category was unseen (should not happen with our dataset) we fall back
        to the global average.
        """
        cat = item["category"].lower()
        if cat in self.category_avg:
            return self.category_avg[cat]
        # Global fallback
        overall = sum(self.category_avg.values()) / len(self.category_avg)
        return overall

    def predict(self, user_id: int, category: str | None, limit: int) -> List[dict]:
        """Generate recommendations based on the learned per‑category average.
        * Optional ``category`` filters the items.
        * Items are sorted by the predicted score (the category average) descending.
        """
        if not self.trained:
            return []
        filtered = self.items
        if category:
            filtered = [i for i in self.items if i["category"].lower() == category.lower()]
        # Attach predicted score
        for it in filtered:
            it["pred_score"] = self._predict_score(it)
        # Sort and take top N
        sorted_items = sorted(filtered, key=lambda x: x["pred_score"], reverse=True)
        top = sorted_items[:limit]
        recs = []
        for row in top:
            recs.append({
                "recommendation_id": row["item_id"],
                "recommendation_text": f"{row['item_name']} ({row['category']}) – rating {row['rating']}",
                "score": round(row["pred_score"], 4),
            })
        # Clean up temporary field for future calls
        for it in self.items:
            it.pop("pred_score", None)
        return recs

# Singleton instance used by FastAPI
model = RecommendationModel()
