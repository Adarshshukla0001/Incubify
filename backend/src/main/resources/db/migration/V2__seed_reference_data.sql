-- Reference data every environment needs. gen_random_uuid() is built into PostgreSQL 13+.
INSERT INTO amenities (id, name, icon, description, created_at, updated_at) VALUES
 (gen_random_uuid(), 'High-speed Wi-Fi',   'wifi',       'Dedicated high-speed internet',            now(), now()),
 (gen_random_uuid(), 'Meeting Rooms',      'users',      'Bookable meeting and conference rooms',    now(), now()),
 (gen_random_uuid(), 'Power Backup',       'zap',        '24x7 power backup',                        now(), now()),
 (gen_random_uuid(), 'Labs & Prototyping', 'flask-conical','Hardware labs and prototyping space',    now(), now()),
 (gen_random_uuid(), 'Cafeteria',          'coffee',     'On-site cafeteria or pantry',              now(), now()),
 (gen_random_uuid(), 'Parking',            'car',        'Visitor and member parking',               now(), now()),
 (gen_random_uuid(), 'Printing & Scanning','printer',    'Shared printers and scanners',             now(), now()),
 (gen_random_uuid(), 'Air Conditioning',   'wind',       'Fully air-conditioned workspace',          now(), now()),
 (gen_random_uuid(), 'Mentorship Programs','graduation-cap','Regular mentor and investor sessions',  now(), now()),
 (gen_random_uuid(), '24x7 Access',        'clock',      'Round-the-clock member access',            now(), now());

INSERT INTO categories (id, name, description, icon, created_at, updated_at) VALUES
 (gen_random_uuid(), 'Incubator',        'Early-stage startup incubation with mentoring', 'rocket',     now(), now()),
 (gen_random_uuid(), 'Accelerator',      'Time-bound programs to scale a startup quickly', 'trending-up', now(), now()),
 (gen_random_uuid(), 'Co-working Space', 'Flexible shared desks and private cabins',       'building',   now(), now()),
 (gen_random_uuid(), 'Tech Park',        'Large campus for technology companies',          'cpu',        now(), now()),
 (gen_random_uuid(), 'Research Lab',     'University or industry research facilities',     'microscope', now(), now());

INSERT INTO locations (id, city, state, country, latitude, longitude, created_at, updated_at) VALUES
 (gen_random_uuid(), 'Delhi',     'Delhi',       'India', 28.6139, 77.2090, now(), now()),
 (gen_random_uuid(), 'Bengaluru', 'Karnataka',   'India', 12.9716, 77.5946, now(), now()),
 (gen_random_uuid(), 'Hyderabad', 'Telangana',   'India', 17.3850, 78.4867, now(), now()),
 (gen_random_uuid(), 'Mumbai',    'Maharashtra', 'India', 19.0760, 72.8777, now(), now()),
 (gen_random_uuid(), 'Pune',      'Maharashtra', 'India', 18.5204, 73.8567, now(), now()),
 (gen_random_uuid(), 'Chennai',   'Tamil Nadu',  'India', 13.0827, 80.2707, now(), now());
