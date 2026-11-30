import csv, os

categories = ["tech", "health", "finance", "entertainment", "education"]

csv_path = os.path.join(os.path.dirname(__file__), "dataset.csv")

with open(csv_path, "w", newline="", encoding="utf-8") as f:
    writer = csv.writer(f)
    writer.writerow(["item_id", "item_name", "category", "rating"])  # header
    for i in range(1, 501):
        cat = categories[i % len(categories)]
        # deterministic rating between 1.0 and 5.0
        rating = 1 + (i % 5) * 0.8 + (i % 3) * 0.1
        if rating > 5:
            rating = 5.0
        rating = round(rating, 2)
        writer.writerow([i, f"Item {i}", cat, rating])
