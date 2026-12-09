<?php
declare(strict_types=1);
require_once __DIR__ . '/db.php';

$pdo = fauna_db();
$type = ($_GET['type'] ?? 'species') === 'sightings' ? 'sightings' : 'species';

header('Content-Type: text/csv; charset=utf-8');
header('Content-Disposition: attachment; filename="faunafield_' . $type . '.csv"');

$out = fopen('php://output', 'w');
if ($type === 'sightings') {
    fputcsv($out, ['ID', 'Author', 'Species', 'ScientificName', 'Region', 'Category', 'IUCN', 'RareAlert', 'Notes', 'ExpertTip', 'CreatedAt']);
    $rows = $pdo->query('SELECT id, author_name, species_name, scientific_name, region, category, conservation_status, rare_alert, notes, expert_tip, created_at FROM community_sightings ORDER BY created_at DESC');
    foreach ($rows as $r) {
        fputcsv($out, $r);
    }
} else {
    fputcsv($out, ['ID', 'CommonName', 'ScientificName', 'LocalNames', 'Category', 'IUCN', 'Habitat', 'Diet', 'Lifespan', 'Region', 'IDTips', 'SightseeingAreas']);
    $rows = $pdo->query('SELECT id, common_name, scientific_name, local_names, category, conservation_status, habitat, diet, lifespan, region, id_tips, sightseeing_areas FROM species ORDER BY common_name ASC');
    foreach ($rows as $r) {
        fputcsv($out, $r);
    }
}
fclose($out);
