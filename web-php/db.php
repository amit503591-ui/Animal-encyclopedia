<?php
declare(strict_types=1);

function fauna_db(): PDO {
    static $pdo = null;
    if ($pdo instanceof PDO) {
        return $pdo;
    }

    $dbPath = __DIR__ . '/faunafield.sqlite';
    $pdo = new PDO('sqlite:' . $dbPath, null, null, [
        PDO::ATTR_ERRMODE => PDO::ERRMODE_EXCEPTION,
        PDO::ATTR_DEFAULT_FETCH_MODE => PDO::FETCH_ASSOC,
    ]);

    $pdo->exec('
        CREATE TABLE IF NOT EXISTS species (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            common_name TEXT NOT NULL,
            scientific_name TEXT NOT NULL,
            local_names TEXT NOT NULL,
            category TEXT NOT NULL,
            conservation_status TEXT NOT NULL,
            habitat TEXT NOT NULL,
            diet TEXT NOT NULL,
            lifespan TEXT NOT NULL,
            region TEXT NOT NULL,
            id_tips TEXT NOT NULL,
            sightseeing_areas TEXT NOT NULL
        );

        CREATE TABLE IF NOT EXISTS community_sightings (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            author_name TEXT NOT NULL,
            species_name TEXT NOT NULL,
            scientific_name TEXT DEFAULT "",
            region TEXT NOT NULL,
            category TEXT NOT NULL,
            conservation_status TEXT NOT NULL,
            rare_alert INTEGER DEFAULT 0,
            notes TEXT NOT NULL,
            expert_tip TEXT DEFAULT "",
            photo_path TEXT DEFAULT "",
            created_at DATETIME DEFAULT CURRENT_TIMESTAMP
        );
    ');

    $count = (int)$pdo->query('SELECT COUNT(*) FROM species')->fetchColumn();
    if ($count === 0) {
        $seed = [
            ['Bengal Tiger', 'Panthera tigris tigris', 'बाघ (HI), Tigre de Bengala (ES), Tigre du Bengale (FR)', 'Mammal', 'EN', 'Tropical broadleaf forests, mangroves, alluvial grasslands', 'Carnivore — chital, sambar deer, wild boar', '10–15 years', 'Indian Subcontinent', 'Vertical black stripes, white ear ocelli, orange-ochre coat.', 'Jim Corbett, Ranthambore, Sundarbans'],
            ['Resplendent Quetzal', 'Pharomachrus mocinno', 'Quetzal Resplandeciente (ES), Quetzal resplendissant (FR)', 'Bird', 'NT', 'Montane tropical cloud forests (1,300–3,000 m)', 'Frugivore — wild avocados (aguacatillo), insects', '20–25 years', 'Central America', 'Iridescent emerald plumage, crimson breast, twin tail streamers.', 'Monteverde Cloud Forest, San Gerardo de Dota'],
            ['Snow Leopard', 'Panthera uncia', 'हिम तेंदुआ (HI), Leopardo de las nieves (ES)', 'Mammal', 'VU', 'Alpine rocky mountain ridges (3,000–5,500 m)', 'Carnivore — blue sheep, Himalayan ibex, marmots', '10–12 years', 'Central & South Asia', 'Smoky grey fur with dark open rosettes and long thick tail.', 'Hemis National Park, Spiti Valley'],
            ['Golden Eagle', 'Aquila chrysaetos', 'Águila Real (ES), Aigle royal (FR), Tai wa Dhahabu (SW)', 'Bird', 'LC', 'Open alpine highlands, cliffs, tundra', 'Carnivore — hares, marmots, grouse', '20–30 years', 'Northern Hemisphere', 'Golden-buff nape feathers; soars with shallow V dihedral.', 'Scottish Highlands, Yellowstone National Park'],
            ['African Savanna Elephant', 'Loxodonta africana', 'Tembo (SW), Elefante Africano (ES)', 'Mammal', 'EN', 'Sub-Saharan savannas, woodlands, floodplains', 'Herbivore — grasses, bark, acacia pods', '60–70 years', 'Sub-Saharan Africa', 'Continent-shaped ears, concave back, two trunk fingers.', 'Serengeti, Amboseli, Chobe National Park'],
            ['Great Hornbill', 'Buceros bicornis', 'धनेश (HI), Cálao Bicorne (ES)', 'Bird', 'VU', 'Old-growth evergreen tropical forests', 'Frugivore — wild figs, drupes, insects', '35–40 years', 'India & Southeast Asia', 'Curved yellow-black bill with U-shaped casque; loud wingbeats.', 'Kaziranga, Western Ghats, Khao Yai'],
            ['Hawksbill Sea Turtle', 'Eretmochelys imbricata', 'Kasa (SW), Tortuga Carey (ES)', 'Marine', 'CR', 'Tropical coral reefs, lagoons, mangroves', 'Spongivore — reef sponges, sea anemones', '50–60 years', 'Tropical Oceans', 'Pointed hawk-like beak and serrated tortoiseshell carapace.', 'Great Barrier Reef, Seychelles, Bonaire'],
            ['Red Panda', 'Ailurus fulgens', 'लाल पांडा (HI), Panda Rojo (ES)', 'Mammal', 'EN', 'Himalayan temperate bamboo cloud forests', 'Herbivore — bamboo shoots, berries, lichens', '8–12 years', 'Eastern Himalayas', 'Russet coat, white facial mask, ringed bushy tail.', 'Singalila National Park, Langtang']
        ];
        $stmt = $pdo->prepare('
            INSERT INTO species (common_name, scientific_name, local_names, category, conservation_status, habitat, diet, lifespan, region, id_tips, sightseeing_areas)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
        ');
        foreach ($seed as $row) {
            $stmt->execute($row);
        }
    }

    return $pdo;
}
