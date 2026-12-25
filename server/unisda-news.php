<?php
/**
 * Relay API Berita UNISDA untuk LPPAI Corner Android.
 *
 * Upload file ini ke server portal di:
 *   https://lppai.quizb.my.id/api/unisda-news.php
 *
 * Catatan penting:
 *   unisda.ac.id menggunakan Cloudflare Challenge. Minta admin IT UNISDA
 *   untuk whitelist IP server lppai.quizb.my.id di Cloudflare WAF agar
 *   endpoint /wp-json/wp/v2/posts atau /feed/ dapat diakses server ini.
 */

declare(strict_types=1);

header('Content-Type: application/json; charset=utf-8');
header('Cache-Control: public, max-age=300');

$limit = isset($_GET['limit']) ? max(1, min(15, (int) $_GET['limit'])) : 6;
$cacheFile = sys_get_temp_dir() . '/unisda_news_cache_v1.json';
$cacheTtlSeconds = 900; // 15 menit

if (is_file($cacheFile) && (time() - filemtime($cacheFile)) < $cacheTtlSeconds) {
    $cachedRaw = file_get_contents($cacheFile);
    if ($cachedRaw !== false) {
        $cachedData = json_decode($cachedRaw, true);
        if (is_array($cachedData) && !empty($cachedData['ok'])) {
            $cachedData['cached'] = true;
            $cachedData['items'] = array_slice($cachedData['items'] ?? [], 0, $limit);
            echo json_encode($cachedData, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES);
            exit;
        }
    }
}

function httpGet(string $url): array
{
    $ch = curl_init($url);
    curl_setopt_array($ch, [
        CURLOPT_RETURNTRANSFER => true,
        CURLOPT_FOLLOWLOCATION => true,
        CURLOPT_TIMEOUT => 12,
        CURLOPT_CONNECTTIMEOUT => 8,
        CURLOPT_USERAGENT => 'LPPAI-Corner-Portal/1.0 (+https://lppai.quizb.my.id)',
        CURLOPT_HTTPHEADER => ['Accept: application/json, application/xml, text/xml;q=0.9'],
    ]);
    $body = curl_exec($ch);
    $status = (int) curl_getinfo($ch, CURLINFO_HTTP_CODE);
    $error = curl_error($ch);
    curl_close($ch);

    return [$status, $body === false ? '' : $body, $error];
}

function cleanText(string $html, int $maxLength = 0): string
{
    $text = strip_tags($html);
    $text = html_entity_decode($text, ENT_QUOTES | ENT_HTML5, 'UTF-8');
    $text = trim((string) preg_replace('/\s+/u', ' ', $text));
    if ($maxLength > 0 && mb_strlen($text, 'UTF-8') > $maxLength) {
        $text = rtrim(mb_substr($text, 0, $maxLength - 1, 'UTF-8')) . '…';
    }
    return $text;
}

function formatIndonesianDate(?string $dateStr): string
{
    if (!$dateStr) {
        return '';
    }
    $ts = strtotime($dateStr);
    if ($ts === false) {
        return '';
    }
    $months = [
        1 => 'Jan', 2 => 'Feb', 3 => 'Mar', 4 => 'Apr',
        5 => 'Mei', 6 => 'Jun', 7 => 'Jul', 8 => 'Agu',
        9 => 'Sep', 10 => 'Okt', 11 => 'Nov', 12 => 'Des',
    ];
    $day = (int) date('j', $ts);
    $month = $months[(int) date('n', $ts)] ?? date('M', $ts);
    $year = date('Y', $ts);
    return "{$day} {$month} {$year}";
}

function fetchFromWpJson(int $perPage = 15): array
{
    $url = "https://unisda.ac.id/wp-json/wp/v2/posts?_embed=wp:featuredmedia&per_page={$perPage}";
    [$status, $body, $error] = httpGet($url);
    if ($status !== 200 || $body === '') {
        return ['ok' => false, 'status' => $status, 'error' => $error ?: "HTTP {$status}"];
    }

    $posts = json_decode($body, true);
    if (!is_array($posts)) {
        return ['ok' => false, 'status' => $status, 'error' => 'Invalid JSON from wp-json'];
    }

    $items = [];
    foreach ($posts as $post) {
        if (!is_array($post)) {
            continue;
        }
        $title = cleanText((string) ($post['title']['rendered'] ?? ''));
        $link = (string) ($post['link'] ?? '');
        if ($title === '' || $link === '') {
            continue;
        }

        $excerpt = cleanText((string) ($post['excerpt']['rendered'] ?? ''), 150);
        $imageUrl = null;
        $media = $post['_embedded']['wp:featuredmedia'][0] ?? null;
        if (is_array($media)) {
            $imageUrl = $media['media_details']['sizes']['medium_large']['source_url']
                ?? $media['media_details']['sizes']['medium']['source_url']
                ?? $media['source_url']
                ?? null;
        }

        $publishedAt = (string) ($post['date'] ?? '');
        $items[] = [
            'id' => (string) ($post['id'] ?? md5($link)),
            'title' => $title,
            'excerpt' => $excerpt,
            'url' => $link,
            'imageUrl' => $imageUrl,
            'publishedAt' => $publishedAt,
            'publishedLabel' => formatIndonesianDate($publishedAt),
        ];
    }

    return ['ok' => true, 'source' => 'wp-json', 'items' => $items];
}

function fetchFromRss(): array
{
    [$status, $body, $error] = httpGet('https://unisda.ac.id/feed/');
    if ($status !== 200 || $body === '') {
        return ['ok' => false, 'status' => $status, 'error' => $error ?: "HTTP {$status}"];
    }

    libxml_use_internal_errors(true);
    $xml = simplexml_load_string($body);
    if ($xml === false || !isset($xml->channel->item)) {
        return ['ok' => false, 'status' => $status, 'error' => 'Invalid RSS XML'];
    }

    $items = [];
    foreach ($xml->channel->item as $entry) {
        $title = cleanText((string) $entry->title);
        $link = trim((string) $entry->link);
        if ($title === '' || $link === '') {
            continue;
        }

        $descRaw = (string) $entry->description;
        $imageUrl = null;
        if (preg_match('/<img[^>]+src=["\']([^"\']+)["\']/i', $descRaw, $m)) {
            $imageUrl = html_entity_decode($m[1], ENT_QUOTES | ENT_HTML5, 'UTF-8');
        }

        $pubDate = trim((string) $entry->pubDate);
        $items[] = [
            'id' => md5($link),
            'title' => $title,
            'excerpt' => cleanText($descRaw, 150),
            'url' => $link,
            'imageUrl' => $imageUrl,
            'publishedAt' => $pubDate,
            'publishedLabel' => formatIndonesianDate($pubDate),
        ];
    }

    return ['ok' => true, 'source' => 'rss', 'items' => $items];
}

$result = fetchFromWpJson(15);
if (!$result['ok']) {
    $rssResult = fetchFromRss();
    if ($rssResult['ok']) {
        $result = $rssResult;
    }
}

if ($result['ok']) {
    $payload = [
        'ok' => true,
        'source' => $result['source'],
        'cached' => false,
        'updatedAt' => date('c'),
        'items' => $result['items'],
    ];
    @file_put_contents($cacheFile, json_encode($payload, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES));
    $payload['items'] = array_slice($payload['items'], 0, $limit);
    echo json_encode($payload, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES);
    exit;
}

// Fallback ke cache lama bila upstream sedang bermasalah
if (is_file($cacheFile)) {
    $staleRaw = file_get_contents($cacheFile);
    if ($staleRaw !== false) {
        $staleData = json_decode($staleRaw, true);
        if (is_array($staleData) && !empty($staleData['ok'])) {
            $staleData['cached'] = true;
            $staleData['stale'] = true;
            $staleData['items'] = array_slice($staleData['items'] ?? [], 0, $limit);
            echo json_encode($staleData, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES);
            exit;
        }
    }
}

http_response_code(502);
$upstreamStatus = (int) ($result['status'] ?? 0);
$hint = $upstreamStatus === 403
    ? 'Upstream diblokir Cloudflare (HTTP 403). Pastikan IP server portal sudah di-whitelist di Cloudflare unisda.ac.id.'
    : ($result['error'] ?? 'Gagal mengambil feed dari unisda.ac.id');

echo json_encode([
    'ok' => false,
    'error' => $hint,
    'items' => [],
], JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES);
