-- More facilities partners can offer (and clients can filter by). Existing names are left untouched.
INSERT INTO amenities (id, name, icon, description, created_at, updated_at) VALUES
 (gen_random_uuid(), 'Private Cabins',              'door-closed',    'Lockable private cabins for teams',                 now(), now()),
 (gen_random_uuid(), 'Dedicated Hot Desks',         'monitor',        'Flexible hot desks for individuals',                now(), now()),
 (gen_random_uuid(), 'Seminar / Event Hall',        'presentation',   'Hall for workshops, demo days and events',          now(), now()),
 (gen_random_uuid(), 'Video Conferencing',          'video',          'Equipped room for video calls with investors',      now(), now()),
 (gen_random_uuid(), 'Phone Booths',                'phone',          'Quiet booths for calls',                            now(), now()),
 (gen_random_uuid(), 'Pantry & Tea/Coffee',         'cup-soda',       'Pantry with tea and coffee',                        now(), now()),
 (gen_random_uuid(), 'CCTV & Security',             'shield-check',   'CCTV and trained security staff',                   now(), now()),
 (gen_random_uuid(), 'Lockers & Storage',           'archive',        'Lockers and storage space for equipment',           now(), now()),
 (gen_random_uuid(), 'Reception & Mail Handling',   'concierge-bell', 'Front desk, visitor management and mail',           now(), now()),
 (gen_random_uuid(), 'Accessible (Lift / Ramp)',    'accessibility',  'Lift or ramp access',                               now(), now()),
 (gen_random_uuid(), 'Gym / Wellness Area',         'dumbbell',       'Wellness or recreation area',                       now(), now()),
 (gen_random_uuid(), 'Investor / Demo Day Access',  'trending-up',    'Regular investor meets and demo days',              now(), now())
ON CONFLICT ON CONSTRAINT uq_amenities_name DO NOTHING;
