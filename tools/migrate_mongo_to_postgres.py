#!/usr/bin/env python3
"""
OPTIONAL one-off copy of your OLD MongoDB data into the NEW PostgreSQL schema.

!! Starting fresh (and using SEED_DEMO_DATA=true) is simpler and is what I recommend unless you have data
!! you really want to keep. This script was written without access to your database, so run it first in
!! dry-run mode (the default) and read the report before using --execute.

What it does
  * Mongo ObjectIds become UUIDs deterministically (uuid5), so every reference between documents still
    lines up and the script can be re-run safely (ON CONFLICT DO NOTHING).
  * BCrypt password hashes are copied as-is: users keep their passwords.
  * Rows that cannot be linked (e.g. a center whose owner e-mail no longer exists) are skipped and reported.

Usage
  pip install pymongo psycopg2-binary
  # environment variables (do not put real secrets in shell history on shared machines):
  #   MONGO_URI, MONGO_DB, PG_DSN="host=localhost dbname=incubify user=incubify password=..."
  python tools/migrate_mongo_to_postgres.py            # dry run: counts + problems, writes nothing
  python tools/migrate_mongo_to_postgres.py --execute  # really inserts

Run the Spring Boot app ONCE first (so Flyway creates the tables), then stop it before running with --execute.
Timestamps are copied as stored by Mongo (UTC), so they may show a timezone offset versus new rows.
"""
import argparse
import os
import sys
import uuid
from datetime import date, datetime
from decimal import Decimal

NAMESPACE = uuid.UUID("6f1c1d0e-6a53-4b1e-9d57-1c0b1e1d1abc")  # fixed: keeps ids stable between runs
PLANS = {"monthly": "MONTHLY", "quarterly": "QUARTERLY", "halfyearly": "HALF_YEARLY", "yearly": "YEARLY"}


def uid(mongo_id):
    """ObjectId / hex string -> deterministic UUID string (None stays None)."""
    return None if mongo_id is None else str(uuid.uuid5(NAMESPACE, str(mongo_id)))


def num(v):
    if v is None:
        return None
    if hasattr(v, "to_decimal"):  # bson Decimal128
        return v.to_decimal()
    return Decimal(str(v))


def as_date(v):
    if v is None:
        return None
    if isinstance(v, datetime):
        return v.date()
    if isinstance(v, date):
        return v
    return datetime.fromisoformat(str(v)[:10]).date()


def ts(v):
    if isinstance(v, datetime):
        return v.replace(tzinfo=None)
    return datetime.utcnow() if v is None else datetime.fromisoformat(str(v))


def plan_from_label(label):
    return PLANS.get(str(label or "").replace(" ", "").replace("-", "").lower(), "MONTHLY")


def plan_from_days(days):
    days = days or 30
    return "MONTHLY" if days <= 45 else "QUARTERLY" if days <= 135 else "HALF_YEARLY" if days <= 270 else "YEARLY"


def text_list(v):
    return [x for x in (v or []) if isinstance(x, str) and x.strip()]


def transform(db):
    """db: mapping collection name -> list of documents. Returns (tables, problems)."""
    problems, t = [], {k: [] for k in (
        "users", "centers", "center_images", "center_verification_documents", "center_requests",
        "bookings", "reviews", "amenities", "categories", "locations", "locality_intelligence")}
    users_by_email, user_ids = {}, set()

    for d in db.get("users", []):
        email = (d.get("email") or "").strip().lower()
        if not email or not d.get("password") or d.get("role") not in ("CLIENT", "PARTNER", "ADMIN"):
            problems.append(f"user {d.get('_id')}: missing email/password/role, skipped"); continue
        if email in users_by_email:
            problems.append(f"user {d.get('_id')}: duplicate email {email}, skipped"); continue
        i = uid(d["_id"]); users_by_email[email] = i; user_ids.add(i)
        now = ts(d.get("createdAt"))
        t["users"].append(dict(id=i, name=(d.get("name") or email)[:120], email=email, password=d["password"],
                               role=d["role"], status=bool(d.get("status", True)), phone=d.get("phone"),
                               profile_picture=d.get("profilePicture"), created_at=now, updated_at=now))

    center_ids = set()
    for d in db.get("centers", []):
        owner = users_by_email.get((d.get("ownerEmail") or "").strip().lower())
        if not owner:
            problems.append(f"center {d.get('_id')} '{d.get('name')}': owner {d.get('ownerEmail')} not found, skipped"); continue
        i = uid(d["_id"]); center_ids.add(i)
        status = d.get("status") if d.get("status") in ("PENDING", "APPROVED", "REJECTED") else "PENDING"
        avail = d.get("availabilityStatus") if d.get("availabilityStatus") in ("AVAILABLE", "OCCUPIED") else "AVAILABLE"
        t["centers"].append(dict(
            id=i, owner_id=owner, name=(d.get("name") or "Unnamed center")[:200], description=d.get("description"),
            main_image=d.get("mainImage"), address=(d.get("address") or None) and d["address"][:500],
            latitude=d.get("latitude"), longitude=d.get("longitude"), owner_name=d.get("ownerName"),
            owner_phone=d.get("ownerPhone"), monthly_price=num(d.get("monthlyPrice")), yearly_price=num(d.get("yearlyPrice")),
            seating_capacity=d.get("seatingCapacity"), area_square_feet=d.get("areaSquareFeet"), duration=d.get("duration"),
            internet_wifi=bool(d.get("internetWiFi")), meeting_rooms=bool(d.get("meetingRooms")),
            labs_infrastructure=bool(d.get("labsInfrastructure")), rating=float(d.get("rating") or 0),
            total_reviews=int(d.get("totalReviews") or 0), status=status, availability_status=avail,
            created_at=ts(d.get("createdAt")), updated_at=ts(d.get("updatedAt") or d.get("createdAt"))))
        for n, url in enumerate(text_list(d.get("images"))):
            t["center_images"].append(dict(center_id=i, sort_order=n, image_url=url))
        for n, url in enumerate(text_list(d.get("verificationDocuments"))):
            t["center_verification_documents"].append(dict(center_id=i, sort_order=n, document_url=url))

    for d in db.get("center_requests", []):
        c, u = uid(d.get("centerId")), users_by_email.get((d.get("clientEmail") or "").strip().lower()) or uid(d.get("clientId"))
        if c not in center_ids or u not in user_ids:
            problems.append(f"request {d.get('_id')}: center or client missing, skipped"); continue
        st = d.get("status") if d.get("status") in ("PENDING", "APPROVED", "REJECTED", "CANCELLED") else "PENDING"
        try:
            join = as_date(d.get("preferredJoiningDate")) if d.get("preferredJoiningDate") else None
        except ValueError:
            join = None
        t["center_requests"].append(dict(
            id=uid(d["_id"]), center_id=c, client_id=u, note=d.get("note"), status=st, startup_name=d.get("startupName"),
            industry=d.get("industry"), startup_description=d.get("startupDescription"), team_size=d.get("teamSize"),
            seats_required=d.get("seatsRequired"), duration=plan_from_label(d.get("duration")), preferred_joining_date=join,
            additional_requirements=d.get("additionalRequirements"),
            created_at=ts(d.get("createdAt")), updated_at=ts(d.get("updatedAt") or d.get("createdAt"))))

    for d in db.get("bookings", []):
        c, u = uid(d.get("centerId")), users_by_email.get((d.get("clientEmail") or "").strip().lower()) or uid(d.get("clientId"))
        s, e = as_date(d.get("startDate")), as_date(d.get("endDate"))
        if c not in center_ids or u not in user_ids or not s or not e or e <= s:
            problems.append(f"booking {d.get('_id')}: missing center/client/valid dates, skipped"); continue
        st = d.get("status") if d.get("status") in ("PENDING", "CONFIRMED", "CANCELLED", "COMPLETED", "REJECTED") else "PENDING"
        days = (e - s).days
        t["bookings"].append(dict(
            id=uid(d["_id"]), center_id=c, client_id=u, plan=plan_from_days(days), start_date=s, end_date=e,
            duration_days=days, seats=max(int(d.get("seats") or 1), 1), total_price=num(d.get("totalPrice")) or Decimal("0"),
            status=st, payment_id=d.get("paymentId"), payment_status=d.get("paymentStatus"),
            created_at=ts(d.get("createdAt")), updated_at=ts(d.get("updatedAt") or d.get("createdAt"))))

    seen_reviews = set()
    for d in db.get("reviews", []):
        c, u = uid(d.get("centerId")), uid(d.get("clientId"))
        r = d.get("rating")
        if c not in center_ids or u not in user_ids or r is None or not (1 <= float(r) <= 5) or (c, u) in seen_reviews:
            problems.append(f"review {d.get('_id')}: invalid/duplicate/unlinked, skipped"); continue
        seen_reviews.add((c, u))
        t["reviews"].append(dict(id=uid(d["_id"]), center_id=c, client_id=u, rating=float(r), comment=d.get("comment"),
                                 created_at=ts(d.get("createdAt")), updated_at=ts(d.get("updatedAt") or d.get("createdAt"))))

    for table, coll in (("amenities", "amenities"), ("categories", "categories")):
        names = set()
        for d in db.get(coll, []):
            n = (d.get("name") or "").strip()
            if not n or n.lower() in names:
                problems.append(f"{table} {d.get('_id')}: empty/duplicate name, skipped"); continue
            names.add(n.lower())
            t[table].append(dict(id=uid(d["_id"]), name=n[:100], icon=d.get("icon"), description=d.get("description"),
                                 created_at=ts(d.get("createdAt")), updated_at=ts(d.get("updatedAt") or d.get("createdAt"))))

    for d in db.get("locations", []):
        if not (d.get("city") or "").strip():
            continue
        t["locations"].append(dict(id=uid(d["_id"]), city=d["city"].strip()[:100], state=d.get("state"), country=d.get("country"),
                                   latitude=d.get("latitude"), longitude=d.get("longitude"),
                                   created_at=ts(d.get("createdAt")), updated_at=ts(d.get("updatedAt") or d.get("createdAt"))))

    seen_loc = set()
    for d in db.get("locality_intelligence", []):
        c = uid(d.get("centerId"))
        if c not in center_ids or c in seen_loc:
            problems.append(f"locality {d.get('_id')}: center missing/duplicate, skipped"); continue
        seen_loc.add(c)
        row = dict(id=uid(d["_id"]), center_id=c, safety_score=d.get("safetyScore"),
                   connectivity_score=d.get("connectivityScore"), infrastructure_score=d.get("infrastructureScore"),
                   created_at=datetime.utcnow(), updated_at=datetime.utcnow())
        for col, field in (("nearby_metro", "nearbyMetro"), ("nearby_bus_stand", "nearbyBusStand"),
                           ("nearby_railway_station", "nearbyRailwayStation"), ("nearby_airport", "nearbyAirport"),
                           ("nearby_hospitals", "nearbyHospitals"), ("nearby_restaurants", "nearbyRestaurants"),
                           ("nearby_banks", "nearbyBanks"), ("nearby_hotels", "nearbyHotels"),
                           ("nearby_parking", "nearbyParking"), ("nearby_cafes", "nearbyCafes")):
            row[col] = text_list(d.get(field))
        t["locality_intelligence"].append(row)
    return t, problems


INSERT_ORDER = ["users", "centers", "center_images", "center_verification_documents", "center_requests",
                "bookings", "reviews", "amenities", "categories", "locations", "locality_intelligence"]
JSONB_COLUMNS = {"nearby_metro", "nearby_bus_stand", "nearby_railway_station", "nearby_airport", "nearby_hospitals",
                 "nearby_restaurants", "nearby_banks", "nearby_hotels", "nearby_parking", "nearby_cafes"}


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--execute", action="store_true", help="really write to PostgreSQL (default: dry run)")
    args = ap.parse_args()
    try:
        from pymongo import MongoClient
        import psycopg2
        from psycopg2.extras import Json
    except ImportError:
        sys.exit("Install the drivers first:  pip install pymongo psycopg2-binary")

    mongo_uri, mongo_db, pg_dsn = os.environ.get("MONGO_URI"), os.environ.get("MONGO_DB"), os.environ.get("PG_DSN")
    if not (mongo_uri and mongo_db and pg_dsn):
        sys.exit("Set MONGO_URI, MONGO_DB and PG_DSN environment variables first.")

    mdb = MongoClient(mongo_uri)[mongo_db]
    data = {c: list(mdb[c].find()) for c in ("users", "centers", "center_requests", "bookings", "reviews",
                                             "amenities", "categories", "locations", "locality_intelligence")}
    tables, problems = transform(data)

    print("Rows ready to insert:")
    for name in INSERT_ORDER:
        print(f"  {name:32s} {len(tables[name])}")
    print(f"\nProblems ({len(problems)}):")
    for p in problems:
        print("  -", p)
    if not args.execute:
        print("\nDry run only. Re-run with --execute to write to PostgreSQL.")
        return

    conn = psycopg2.connect(pg_dsn)
    try:
        with conn, conn.cursor() as cur:   # one transaction: all or nothing
            for name in INSERT_ORDER:
                for row in tables[name]:
                    cols = list(row)
                    values = [Json(row[c]) if c in JSONB_COLUMNS else row[c] for c in cols]
                    cur.execute(f"INSERT INTO {name} ({', '.join(cols)}) VALUES ({', '.join(['%s'] * len(cols))}) "
                                "ON CONFLICT DO NOTHING", values)
        print("\nDone. Existing rows (same ids / unique keys) were left untouched.")
    finally:
        conn.close()


if __name__ == "__main__":
    main()
