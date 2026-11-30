import json
from model import model

# 1️⃣ Train – this will load the 500‑row CSV
train_result = model.train([])  # payload ignored, dataset.csv is read
print('Train result:', train_result)

# 2️⃣ Get recommendations – ask for top 5 tech items
recs = model.predict(user_id=1, category='tech', limit=5)
print('Recommendations (tech, top 5):')
print(json.dumps(recs, indent=2))
