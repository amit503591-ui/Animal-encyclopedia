<?php
declare(strict_types=1);
require_once __DIR__ . '/db.php';

$pdo = fauna_db();
$q = trim((string)($_GET['q'] ?? ''));
$category = trim((string)($_GET['category'] ?? 'All'));
$status = trim((string)($_GET['status'] ?? 'All'));
$lang = trim((string)($_GET['lang'] ?? 'en'));
$flash = '';

if ($_SERVER['REQUEST_METHOD'] === 'POST' && isset($_POST['action']) && $_POST['action'] === 'add_sighting') {
    $author = mb_substr(trim((string)($_POST['author_name'] ?? 'Field Researcher')), 0, 80);
    $spName = mb_substr(trim((string)($_POST['species_name'] ?? '')), 0, 120);
    $sciName = mb_substr(trim((string)($_POST['scientific_name'] ?? '')), 0, 120);
    $region = mb_substr(trim((string)($_POST['region'] ?? '')), 0, 120);
    $cat = in_array($_POST['category'] ?? '', ['Mammal', 'Bird', 'Reptile', 'Amphibian', 'Marine', 'Other'], true) ? $_POST['category'] : 'Bird';
    $st = in_array($_POST['conservation_status'] ?? '', ['LC', 'NT', 'VU', 'EN', 'CR'], true) ? $_POST['conservation_status'] : 'LC';
    $rare = isset($_POST['rare_alert']) ? 1 : 0;
    $notes = mb_substr(trim((string)($_POST['notes'] ?? '')), 0, 1500);
    $tip = mb_substr(trim((string)($_POST['expert_tip'] ?? '')), 0, 800);

    $photoPath = '';
    if (!empty($_FILES['photo']['tmp_name']) && is_uploaded_file($_FILES['photo']['tmp_name'])) {
        $finfo = new finfo(FILEINFO_MIME_TYPE);
        $mime = $finfo->file($_FILES['photo']['tmp_name']);
        $allowed = ['image/jpeg' => 'jpg', 'image/png' => 'png', 'image/webp' => 'webp'];
        if (isset($allowed[$mime]) && $_FILES['photo']['size'] <= 5 * 1024 * 1024) {
            $uploadDir = __DIR__ . '/uploads';
            if (!is_dir($uploadDir)) {
                mkdir($uploadDir, 0755, true);
            }
            $fileName = 'sighting_' . bin2hex(random_bytes(8)) . '.' . $allowed[$mime];
            if (move_uploaded_file($_FILES['photo']['tmp_name'], $uploadDir . '/' . $fileName)) {
                $photoPath = 'uploads/' . $fileName;
            }
        }
    }

    if ($spName !== '' && $region !== '' && $notes !== '') {
        $insert = $pdo->prepare('
            INSERT INTO community_sightings (author_name, species_name, scientific_name, region, category, conservation_status, rare_alert, notes, expert_tip, photo_path)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
        ');
        $insert->execute([$author ?: 'Field Researcher', $spName, $sciName, $region, $cat, $st, $rare, $notes, $tip, $photoPath]);
        $flash = 'Sighting shared to the community forum.';
    }
}

$sql = 'SELECT * FROM species WHERE 1=1';
$params = [];
if ($q !== '') {
    $sql .= ' AND (common_name LIKE ? OR scientific_name LIKE ? OR local_names LIKE ? OR habitat LIKE ? OR region LIKE ?)';
    $like = '%' . $q . '%';
    array_push($params, $like, $like, $like, $like, $like);
}
if ($category !== '' && $category !== 'All') {
    $sql .= ' AND category = ?';
    $params[] = $category;
}
if ($status !== '' && $status !== 'All') {
    $sql .= ' AND conservation_status = ?';
    $params[] = $status;
}
$sql .= ' ORDER BY common_name ASC';

$stmt = $pdo->prepare($sql);
$stmt->execute($params);
$speciesList = $stmt->fetchAll();

$sightings = $pdo->query('SELECT * FROM community_sightings ORDER BY created_at DESC LIMIT 20')->fetchAll();

function e(string $s): string {
    return htmlspecialchars($s, ENT_QUOTES | ENT_SUBSTITUTE, 'UTF-8');
}
?>
<!DOCTYPE html>
<html lang="<?= e($lang) ?>">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>FaunaField — Wildlife &amp; Bird Encyclopedia</title>
  <link rel="stylesheet" href="style.css" />
</head>
<body>
  <header class="topbar">
    <div class="brand">
      <h1>FaunaField</h1>
      <span class="subtitle">Global Wildlife &amp; Bird Field Encyclopedia</span>
    </div>
    <div class="actions">
      <a class="btn-outline" href="export.php?type=species">Export Species CSV</a>
      <a class="btn-outline" href="export.php?type=sightings">Export Sightings CSV</a>
      <button type="button" id="themeToggle" class="btn-primary">Dark Mode</button>
    </div>
  </header>

  <main class="container">
    <?php if ($flash !== ''): ?>
      <div class="alert-success"><?= e($flash) ?></div>
    <?php endif; ?>

    <section class="filter-bar">
      <form method="get" class="filter-form">
        <input type="text" name="q" value="<?= e($q) ?>" placeholder="Search animals, birds, scientific names, habitats..." />
        <select name="category">
          <?php foreach (['All', 'Mammal', 'Bird', 'Reptile', 'Amphibian', 'Marine'] as $c): ?>
            <option value="<?= e($c) ?>" <?= $category === $c ? 'selected' : '' ?>><?= e($c) ?></option>
          <?php endforeach; ?>
        </select>
        <select name="status">
          <?php foreach (['All', 'CR', 'EN', 'VU', 'NT', 'LC'] as $st): ?>
            <option value="<?= e($st) ?>" <?= $status === $st ? 'selected' : '' ?>>IUCN: <?= e($st) ?></option>
          <?php endforeach; ?>
        </select>
        <select name="lang">
          <?php foreach (['en' => 'English', 'es' => 'Español', 'fr' => 'Français', 'hi' => 'हिन्दी', 'sw' => 'Kiswahili'] as $code => $label): ?>
            <option value="<?= e($code) ?>" <?= $lang === $code ? 'selected' : '' ?>><?= e($label) ?></option>
          <?php endforeach; ?>
        </select>
        <button type="submit" class="btn-primary">Filter</button>
      </form>
    </section>

    <section>
      <h2>Wildlife &amp; Bird Field Guide (<?= count($speciesList) ?>)</h2>
      <div class="grid">
        <?php foreach ($speciesList as $sp): ?>
          <article class="card">
            <div class="card-head">
              <div>
                <h3><?= e($sp['common_name']) ?></h3>
                <p class="sci"><?= e($sp['scientific_name']) ?></p>
              </div>
              <span class="badge status-<?= e($sp['conservation_status']) ?>"><?= e($sp['conservation_status']) ?></span>
            </div>
            <p class="meta"><?= e($sp['category']) ?> · <?= e($sp['region']) ?></p>
            <dl class="facts">
              <dt>Local Names</dt><dd><?= e($sp['local_names']) ?></dd>
              <dt>Habitat</dt><dd><?= e($sp['habitat']) ?></dd>
              <dt>Diet</dt><dd><?= e($sp['diet']) ?></dd>
              <dt>Lifespan</dt><dd><?= e($sp['lifespan']) ?></dd>
              <dt>ID Tips</dt><dd><?= e($sp['id_tips']) ?></dd>
              <dt>Sightseeing Areas</dt><dd><?= e($sp['sightseeing_areas']) ?></dd>
            </dl>
          </article>
        <?php endforeach; ?>
      </div>
    </section>

    <section class="forum-section">
      <h2>Community Sightings Forum &amp; Rare Species Alerts</h2>
      <form method="post" enctype="multipart/form-data" class="sighting-form">
        <input type="hidden" name="action" value="add_sighting" />
        <div class="form-row">
          <input type="text" name="author_name" placeholder="Your Name" required />
          <input type="text" name="species_name" placeholder="Species Name *" required />
          <input type="text" name="scientific_name" placeholder="Scientific Name" />
          <input type="text" name="region" placeholder="Park / Region *" required />
        </div>
        <div class="form-row">
          <select name="category">
            <option value="Bird">Bird</option>
            <option value="Mammal">Mammal</option>
            <option value="Reptile">Reptile</option>
            <option value="Amphibian">Amphibian</option>
            <option value="Marine">Marine</option>
          </select>
          <select name="conservation_status">
            <option value="LC">LC</option>
            <option value="NT">NT</option>
            <option value="VU">VU</option>
            <option value="EN">EN</option>
            <option value="CR">CR</option>
          </select>
          <input type="file" name="photo" accept="image/jpeg,image/png,image/webp" />
          <label class="checkbox-label"><input type="checkbox" name="rare_alert" value="1" /> Rare Species Alert</label>
        </div>
        <textarea name="notes" rows="2" placeholder="Field sighting observations *" required></textarea>
        <input type="text" name="expert_tip" placeholder="Expert identification tip (optional)" />
        <button type="submit" class="btn-primary">Publish Sighting</button>
      </form>

      <div class="grid">
        <?php foreach ($sightings as $s): ?>
          <article class="card">
            <?php if ((int)$s['rare_alert'] === 1): ?>
              <div class="rare-banner">RARE SPECIES ALERT</div>
            <?php endif; ?>
            <div class="card-head">
              <div>
                <h3><?= e($s['species_name']) ?></h3>
                <p class="meta"><?= e($s['author_name']) ?> · <?= e($s['region']) ?> · <?= e($s['created_at']) ?></p>
              </div>
              <span class="badge status-<?= e($s['conservation_status']) ?>"><?= e($s['conservation_status']) ?></span>
            </div>
            <?php if (!empty($s['photo_path'])): ?>
              <img src="<?= e($s['photo_path']) ?>" alt="<?= e($s['species_name']) ?>" class="sighting-photo" />
            <?php endif; ?>
            <p><?= e($s['notes']) ?></p>
            <?php if (!empty($s['expert_tip'])): ?>
              <p class="tip"><strong>Expert Tip:</strong> <?= e($s['expert_tip']) ?></p>
            <?php endif; ?>
          </article>
        <?php endforeach; ?>
      </div>
    </section>
  </main>

  <script>
    const btn = document.getElementById('themeToggle');
    if (localStorage.getItem('fauna_dark') === '1') document.body.classList.add('dark');
    btn.addEventListener('click', () => {
      document.body.classList.toggle('dark');
      localStorage.setItem('fauna_dark', document.body.classList.contains('dark') ? '1' : '0');
    });
    if ('serviceWorker' in navigator) {
      navigator.serviceWorker.register('sw.js').catch(() => {});
    }
  </script>
</body>
</html>
