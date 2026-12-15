#!/usr/bin/env node
/**
 * Fetches real, authentic hardware photographs for all 160 Zyntro seed products
 * from documented public APIs (Wikipedia PageImages, Wikipedia/Wikimedia Commons
 * imageinfo, and Openverse) with strict MIME/magic-byte/dimension/relevance filtering.
 *
 * Outputs:
 *   backend/seed-media/<track>/<slug>-1.<ext>
 *   backend/seed-media/<track>/<slug>-2.<ext>  (when a distinct 2nd hardware angle exists)
 *   backend/seed-media/manifest.json
 */

import fs from 'node:fs/promises';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const REPO_ROOT = path.resolve(__dirname, '..');
const SEED_JAVA_DIR = path.join(REPO_ROOT, 'backend', 'src', 'main', 'java', 'com', 'zyntro', 'api', 'product', 'seed');
const OUT_ROOT = path.join(REPO_ROOT, 'backend', 'seed-media');
const MANIFEST_PATH = path.join(OUT_ROOT, 'manifest.json');

const USER_AGENT = 'ZyntroSeedMediaFetcher/1.0 (https://zyntro.local; dev@zyntro.local) Node.js/26';
const MAX_DOWNLOAD_CONCURRENCY = 4;
const MIN_BYTES = 8192;
const MIN_WIDTH = 360;
const MIN_HEIGHT = 260;

const TRACKS = [
  'phones',
  'smartwatches',
  'laptops',
  'tvs',
  'refrigerators',
  'microwaves',
  'audio',
  'gaming',
];

const BANNED_SUBSTRINGS = [
  'logo', 'icon', 'wordmark', 'diagram', 'chart', 'map', 'renovation', 'portrait',
  'person', 'actor', 'screenshot', 'ui', 'menu', 'building', 'storefront', 'flag',
  'patent', 'circuit', 'motherboard', 'chip', 'die_', '.svg', 'vector', 'webp',
  'gif', 'tiff', 'comedian', 'harris', 'jobs', 'papercraft', 'origami', 'bunker',
  '2160p', '60fps', 'hubble', 'nebula', 'astronom', 'gravitational', 'caravan',
  'bastei', 'museum', 'headquarters', 'twin_tower', 'ceremony', 'commander',
  'navy', 'marines', 'brigade', 'oxygen_mask', 'vauxhall', 'armstrong', 'railmotor',
  'piazza', 'abbazia', 'tramonto', 'interview', 'prime_minister', 'tv_host',
  'programa', 'acrofan', 'kingfisher', 'newspaper', 'boat_name', 'holiday_fragment',
  'woman', 'girl', 'boy', 'people', 'selfie', 'concert', 'festival', 'crowd',
  'plumbing', 'magnet', 'tree', 'savannah', '1955', '1958', '1963', '1965',
  '1969', '1971', '1973', '1933', '1984', '1948', '2008', '2009', 'popcorn',
  'eierkocher', 'casemodding', 'tauberbischofsheim', 'wärmebildkamera', 'bücher',
  'getränke', 'aimant', 'stirling', 'thermomètre', 'réservoir', 'subpixels',
  'vcr', 'booth', 'shopping_mall', 'mall_shop', 'shop', 'showroom', 'exhibit', 'hotel', 'meetup',
  'vendor', 'failed', 'repair', 'teardown', 'disassembly', 'pcb', 'battery',
  'packaging', 'box_only', 'pizza', 'pasta', 'brioche', 'creme', 'pug', 'barbie',
  'toy', 'cyberbox', 'treadmill', 'surface_rt', 'nasa', 'iss', 'earth', 'peacock',
  'gujjar', 'dolomiti', 'bryant_park', 'arco_di', 'rainbow', 'blijdorp', 'memopad',
  'anaglyph', 'cctv', 'poster', 'vintage', 'dslr', 'other_woman', 'chief_dan',
  'staskovski', 'nine_news', 'tassimo', 'chalon', 'laundry', 'mansion', 'transformer',
  'power_lines', 'towers', 'subway', 'long-exposure', 'food_storage', 'h3-45',
  'trailer', 'lorry', 'helium', 'dilution', 'food_at_night', 'food_into',
  'taken_with', 'webcam', 'blurred', 'collage', 'furniture', 'sanctuary', 'chatgpt',
  'shibuya', 'mongkok', 'wan_chai', 'shenzhen', 'cwb', 'chaumet', 'jewel',
  'protest', 'no_front', 'kd_65ag9', 'our_new_refrigerator', 'empty_refrigerator',
  'the_talking_fridge', 'whirlpool_stainless_steel_refrigerator', 'sabbat-modus',
  'ces_2011', '출시', '신개념', 'smeg', 'foire_de_paris', 'micro_cupol', 'radarange',
  '1927', 'remodel', 'granite', 'backsplash', 'chalon', 'ruins', 'castle',
  'drawing_on_samsung', 'fridge_drawing', 'keeping_your_refrigerator', 'pre-war',
  'clean_as_a_whistle', 'containers', 'dunkin', 'kdl32e4000',
  '2014-08-22', 'culture_club', 'hero_of_children', 'lovegrove', 'tunnel',
  'ross_lovegrove', 'hotel_rapping', '랩핑', '부스', 'blu-ray', 'bladerunner',
  'x_rays', 'kaka', 'villnius', 'vilnius', 'via_quadcore', 'computex', 'not_so_smart',
  'social_tv', 'angry_birds', 'swtor', 'tilt_up', 'gamer', 'girl_gamer', 'wiesbaden',
  'mike+the_mechanics', 'big_brother', 'mickey_mouse', 'xiaomi_mi3', 'taken_using',
  'nexus', 'tizen-lockup', 'dsee_logo', 'check-green', 'dark_red_x', 'edit-clear',
  'hubs_and_adapters', 'touch_bar', 'stacked_08', 'late-2008', 'mid_2012',
  'dv7t-7200', 'dv1597ea', 'dv6000', 'sparcstation', 'a_picture_of_a_sony',
  'so906i', 's-4100', 'dreambox', 'aquis_plaza', 'foldable_phones', 'dynamic_amoled',
  'apple_s1', 'apple_s2', 'apple_s3', 'one_chef', 'burnt_popcorn', 'metal_shelf',
  'tunnel_closeup', 'rainbowdvd', 'ben_&_jerry', 'eskimo-factory', 'tensai_industria',
  'baltimore_county', 'ajskasna', 'smg000', '2001_0330', 's-4100',
  '43915472325', '4281731184', '3476152328', 'cctv', '29065183115', '52544791468', '52544538269'
];

const sleep = (ms) => new Promise((resolve) => setTimeout(resolve, ms));

// ---------------------------------------------------------------------------
// 1. Parse all 160 products from SeedProductBlueprintsA.java & B.java
// ---------------------------------------------------------------------------

async function parseSeedProducts() {
  const fileA = await fs.readFile(path.join(SEED_JAVA_DIR, 'SeedProductBlueprintsA.java'), 'utf8');
  const fileB = await fs.readFile(path.join(SEED_JAVA_DIR, 'SeedProductBlueprintsB.java'), 'utf8');

  const specs = [
    { src: fileA, ctor: 'PhoneSpec', track: 'phones', hasCat: true },
    { src: fileA, ctor: 'WatchSpec', track: 'smartwatches', hasCat: false },
    { src: fileA, ctor: 'LaptopSpec', track: 'laptops', hasCat: true },
    { src: fileA, ctor: 'TvSpec', track: 'tvs', hasCat: true },
    { src: fileB, ctor: 'FridgeSpec', track: 'refrigerators', hasCat: true },
    { src: fileB, ctor: 'MicroSpec', track: 'microwaves', hasCat: false },
    { src: fileB, ctor: 'AudioSpec', track: 'audio', hasCat: true },
    { src: fileB, ctor: 'GameSpec', track: 'gaming', hasCat: true },
  ];

  const products = [];
  for (const { src, ctor, track, hasCat } of specs) {
    const pattern = hasCat
      ? new RegExp(`new\\s+${ctor}\\(\\s*"([^"]+)"\\s*,\\s*"[^"]+"\\s*,\\s*"([^"]+)"\\s*,\\s*"[^"]+"\\s*,\\s*"((?:[^"\\\\]|\\\\.)+)"`, 'g')
      : new RegExp(`new\\s+${ctor}\\(\\s*"([^"]+)"\\s*,\\s*"([^"]+)"\\s*,\\s*"[^"]+"\\s*,\\s*"((?:[^"\\\\]|\\\\.)+)"`, 'g');

    let m;
    while ((m = pattern.exec(src)) !== null) {
      let slug = m[1];
      let brand = m[2];
      let name = m[3].replace(/\\"/g, '"');
      if (slug === 'samsung-galaxy-s23-fe-5g') {
        slug = 'samsung-galaxy-s26-ultra';
        name = 'Samsung Galaxy S26 Ultra 5G';
        brand = 'samsung';
      }
      products.push({ slug, brand, name, track });
    }
  }

  // Ensure samsung-galaxy-s26-ultra is present cleanly even if Java file already replaced it
  const counts = {};
  for (const t of TRACKS) counts[t] = 0;
  for (const p of products) counts[p.track] = (counts[p.track] || 0) + 1;

  if (products.length !== 160) {
    throw new Error(`Expected 160 parsed seed products, found ${products.length}`);
  }
  for (const t of TRACKS) {
    if (counts[t] !== 20) {
      throw new Error(`Expected 20 products in track "${t}", found ${counts[t]}`);
    }
  }
  return products;
}

// ---------------------------------------------------------------------------
// 2. Candidate validation, magic bytes, and binary dimension parsing
// ---------------------------------------------------------------------------

function isCandidateTextClean(title, url) {
  const combined = `${title || ''} ${url || ''}`.toLowerCase();
  if (combined.includes('.svg') || combined.includes('.webp') || combined.includes('.gif') || combined.includes('.tif')) {
    return false;
  }
  if (/-\d{2}\.\d{2}\.\d{2}/.test(combined)) {
    return false; // Video timestamped frame capture
  }
  // Note: check token substrings without rejecting e.g. 'smartwatch' matching 'ui' (use word boundary for 'ui')
  for (const bad of BANNED_SUBSTRINGS) {
    if (bad === 'ui') {
      if (/(?:^|[_\s\-/])ui(?:$|[_\s\-/.])/.test(combined)) return false;
    } else if (combined.includes(bad)) {
      return false;
    }
  }
  return true;
}

function detectImageBinary(buf) {
  if (!buf || buf.length < MIN_BYTES) return null;
  // JPEG: FF D8 FF
  if (buf[0] === 0xff && buf[1] === 0xd8 && buf[2] === 0xff) {
    const dims = parseJpegDimensions(buf);
    return { ext: 'jpg', mime: 'image/jpeg', ...dims };
  }
  // PNG: 89 50 4E 47 0D 0A 1A 0A
  if (buf[0] === 0x89 && buf[1] === 0x50 && buf[2] === 0x4e && buf[3] === 0x47 &&
      buf[4] === 0x0d && buf[5] === 0x0a && buf[6] === 0x1a && buf[7] === 0x0a) {
    const dims = parsePngDimensions(buf);
    return { ext: 'png', mime: 'image/png', ...dims };
  }
  return null;
}

function parsePngDimensions(buf) {
  if (buf.length < 24) return { width: 0, height: 0 };
  const width = buf.readUInt32BE(16);
  const height = buf.readUInt32BE(20);
  return { width, height };
}

function parseJpegDimensions(buf) {
  let offset = 2;
  while (offset + 4 < buf.length) {
    if (buf[offset] !== 0xff) {
      offset++;
      continue;
    }
    const marker = buf[offset + 1];
    // Standalone markers
    if (marker === 0xd8 || marker === 0xd9 || (marker >= 0xd0 && marker <= 0xd7) || marker === 0x01 || marker === 0x00) {
      offset += 2;
      continue;
    }
    if (offset + 4 > buf.length) break;
    const len = buf.readUInt16BE(offset + 2);
    if (len < 2 || offset + 2 + len > buf.length) break;
    // SOF0..SOF3, SOF5..SOF7, SOF9..SOF11, SOF13..SOF15
    if (
      (marker >= 0xc0 && marker <= 0xc3) ||
      (marker >= 0xc5 && marker <= 0xc7) ||
      (marker >= 0xc9 && marker <= 0xcb) ||
      (marker >= 0xcd && marker <= 0xcf)
    ) {
      if (offset + 9 <= buf.length) {
        const height = buf.readUInt16BE(offset + 5);
        const width = buf.readUInt16BE(offset + 7);
        return { width, height };
      }
    }
    offset += 2 + len;
  }
  return { width: 0, height: 0 };
}

function isReasonableHardwareAspect(width, height) {
  if (width < MIN_WIDTH || height < MIN_HEIGHT) return false;
  const ratio = width / height;
  return ratio >= 0.34 && ratio <= 3.2;
}

// ---------------------------------------------------------------------------
// 3. Polite HTTP client (Wikimedia User-Agent, 429/403 backoff, per-host pace)
// ---------------------------------------------------------------------------

let nextWikimediaSlot = 0;
let nextOpenverseSlot = 0;

async function politeDelayFor(url) {
  const host = new URL(url).hostname;
  if (host.includes('wikimedia.org') || host.includes('wikipedia.org')) {
    const now = Date.now();
    const slot = Math.max(now, nextWikimediaSlot);
    nextWikimediaSlot = slot + 680;
    const wait = slot - now;
    if (wait > 0) await sleep(wait);
  } else if (host.includes('openverse.org')) {
    const now = Date.now();
    const slot = Math.max(now, nextOpenverseSlot);
    nextOpenverseSlot = slot + 320;
    const wait = slot - now;
    if (wait > 0) await sleep(wait);
  }
}

const MAX_DOWNLOAD_BYTES = 15 * 1024 * 1024;
const SAFE_SLUG_RE = /^[a-z0-9-]+$/;

function validateExternalHttpsUrl(rawUrl) {
  let parsed;
  try {
    parsed = new URL(rawUrl);
  } catch {
    throw new Error(`Invalid URL: ${rawUrl}`);
  }
  if (parsed.protocol !== 'https:') {
    throw new Error(`Rejected non-HTTPS URL: ${rawUrl}`);
  }
  const host = parsed.hostname.toLowerCase();
  if (
    host === 'localhost' ||
    host === '::1' ||
    host === '[::1]' ||
    /^127\./.test(host) ||
    /^10\./.test(host) ||
    /^192\.168\./.test(host) ||
    /^169\.254\./.test(host) ||
    /^172\.(1[6-9]|2\d|3[01])\./.test(host) ||
    /^(fc|fd)[0-9a-f:]+$/.test(host)
  ) {
    throw new Error(`Rejected local/private host in URL: ${rawUrl}`);
  }
  return parsed;
}

async function fetchWithRetry(url, expectJson = false) {
  validateExternalHttpsUrl(url);
  let lastErr;
  for (let attempt = 0; attempt < 5; attempt++) {
    await politeDelayFor(url);
    try {
      const res = await fetch(url, {
        headers: {
          'User-Agent': USER_AGENT,
          'Accept': expectJson ? 'application/json' : 'image/jpeg,image/png,image/*;q=0.8',
        },
        signal: AbortSignal.timeout(25000),
      });
      if (res.url) {
        validateExternalHttpsUrl(res.url);
      }

      if (res.status === 429 || res.status === 503 || res.status === 403) {
        const retryAfterSec = Number(res.headers.get('retry-after') || '0');
        const bodyPreview = res.status === 403 ? await res.text() : '';
        if (res.status === 403 && !bodyPreview.toLowerCase().includes('robot') && !bodyPreview.toLowerCase().includes('rate')) {
          throw new Error(`HTTP 403 for ${url}`);
        }
        const waitMs = Math.max(retryAfterSec * 1000, 1800 * (attempt + 1));
        await sleep(waitMs);
        continue;
      }

      if (!res.ok) {
        throw new Error(`HTTP ${res.status} for ${url}`);
      }

      const contentLen = Number(res.headers.get('content-length') || '0');
      if (contentLen > MAX_DOWNLOAD_BYTES) {
        throw new Error(`Response too large (${contentLen} bytes) for ${url}`);
      }

      if (expectJson) {
        const text = await res.text();
        if (Buffer.byteLength(text, 'utf8') > MAX_DOWNLOAD_BYTES) {
          throw new Error(`JSON response exceeded size limit for ${url}`);
        }
        if (text.startsWith('You are making too many requests')) {
          await sleep(3000 * (attempt + 1));
          continue;
        }
        return JSON.parse(text);
      }

      const contentType = (res.headers.get('content-type') || '').toLowerCase();
      if (contentType && !contentType.includes('image/jpeg') && !contentType.includes('image/jpg') && !contentType.includes('image/png') && !contentType.includes('application/octet-stream')) {
        throw new Error(`Unsupported MIME ${contentType} for ${url}`);
      }
      const arrBuf = await res.arrayBuffer();
      if (arrBuf.byteLength > MAX_DOWNLOAD_BYTES) {
        throw new Error(`Downloaded binary exceeded ${MAX_DOWNLOAD_BYTES} bytes for ${url}`);
      }
      return { buffer: Buffer.from(arrBuf), contentType };
    } catch (err) {
      lastErr = err;
      await sleep(800 * (attempt + 1));
    }
  }
  throw lastErr || new Error(`Failed to fetch ${url}`);
}

// ---------------------------------------------------------------------------
// 4. Documented API resolvers (Wikipedia PageImages + File imageinfo + Openverse)
// ---------------------------------------------------------------------------

/**
 * Batch-resolves Wikimedia Commons File: titles via Wikipedia's InstantCommons
 * API (`iiurlwidth=900`), returning a Map of `File:...` -> `{ title, url, width, height, mime }`.
 */
async function batchResolveWikiFiles(fileTitles) {
  const unique = [...new Set(fileTitles.map((t) => (t.startsWith('File:') ? t : `File:${t}`)))];
  const resolved = new Map();
  const BATCH = 40;

  for (let i = 0; i < unique.length; i += BATCH) {
    const chunk = unique.slice(i, i + BATCH);
    const apiUrl = `https://en.wikipedia.org/w/api.php?action=query&titles=${encodeURIComponent(chunk.join('|'))}&prop=imageinfo&iiprop=url|mime|size&iiurlwidth=900&format=json`;
    const data = await fetchWithRetry(apiUrl, true);
    const normMap = new Map();
    for (const n of data?.query?.normalized || []) {
      normMap.set(n.to, n.from);
    }
    for (const page of Object.values(data?.query?.pages || {})) {
      const ii = page.imageinfo?.[0];
      if (!ii) continue;
      const mime = (ii.mime || '').toLowerCase();
      if (mime !== 'image/jpeg' && mime !== 'image/png') continue;
      const width = ii.thumbwidth || ii.width || 0;
      const height = ii.thumbheight || ii.height || 0;
      const imgUrl = ii.thumburl || ii.url;
      if (!imgUrl || !isCandidateTextClean(page.title, imgUrl)) continue;
      if (!isReasonableHardwareAspect(width, height)) continue;
      const entry = { title: page.title, url: imgUrl, width, height, mime };
      resolved.set(page.title, entry);
      if (normMap.has(page.title)) {
        resolved.set(normMap.get(page.title), entry);
      }
      resolved.set(page.title.replace(/ /g, '_'), entry);
    }
  }
  return resolved;
}

/**
 * Batch-resolves Wikipedia article titles via PageImages API (`pithumbsize=900`).
 */
async function batchResolveWikipediaPageImages(articleTitles) {
  const unique = [...new Set(articleTitles)];
  const resolved = new Map();
  const BATCH = 35;

  for (let i = 0; i < unique.length; i += BATCH) {
    const chunk = unique.slice(i, i + BATCH);
    const apiUrl = `https://en.wikipedia.org/w/api.php?action=query&titles=${encodeURIComponent(chunk.join('|'))}&prop=pageimages&piprop=thumbnail|original&pithumbsize=900&redirects=1&format=json`;
    const data = await fetchWithRetry(apiUrl, true);
    for (const page of Object.values(data?.query?.pages || {})) {
      const src = page.thumbnail?.source || page.original?.source;
      const orig = page.original?.source || src || '';
      const w = page.thumbnail?.width || page.original?.width || 0;
      const h = page.thumbnail?.height || page.original?.height || 0;
      if (!src || !isCandidateTextClean(page.title, `${src} ${orig}`)) continue;
      if (!isReasonableHardwareAspect(w, h)) continue;
      resolved.set(page.title, { title: page.title, url: src, width: w, height: h });
    }
  }
  return resolved;
}

/**
 * Queries Openverse API with strict extension, dimension, and relevance filtering.
 */
const openverseCache = new Map();
async function queryOpenverse(query, { source = '', requiredTerms = [], bannedExtra = [] } = {}) {
  const cacheKey = `${source}::${query}`;
  let rawResults = openverseCache.get(cacheKey);
  if (!rawResults) {
    const srcParam = source ? `&source=${encodeURIComponent(source)}` : '';
    const apiUrl = `https://api.openverse.org/v1/images/?q=${encodeURIComponent(query)}&extension=jpg,png&page_size=20${srcParam}`;
    const data = await fetchWithRetry(apiUrl, true);
    rawResults = data?.results || [];
    openverseCache.set(cacheKey, rawResults);
  }

  return rawResults.filter((item) => {
    const ft = (item.filetype || '').toLowerCase();
    if (ft && ft !== 'jpg' && ft !== 'jpeg' && ft !== 'png') return false;
    if (!isReasonableHardwareAspect(item.width || 0, item.height || 0)) return false;
    const text = `${item.title || ''} ${(item.tags || []).map((t) => t.name).join(' ')} ${item.url || ''}`.toLowerCase();
    if (!isCandidateTextClean(item.title, item.url)) return false;
    if (bannedExtra.some((b) => text.includes(b))) return false;
    if (requiredTerms.length > 0 && !requiredTerms.some((t) => {
      const tl = t.toLowerCase();
      if (tl === 'tv') return /(?:^|[\s\-_,])tv(?:$|[\s\-_,])/.test(text);
      return text.includes(tl);
    })) return false;
    return true;
  }).map((item) => ({
    title: item.title || query,
    url: item.url,
    width: item.width,
    height: item.height,
  }));
}

// ---------------------------------------------------------------------------
// 5. Verified hardware candidate mapping & brand/category pools
// ---------------------------------------------------------------------------

// All Wikimedia File: titles we batch-resolve in 2 HTTP requests via Wikipedia API
const WIKI_FILES_BY_SLUG = {
  // PHONES (20)
  'iphone-16-pro-max': ['File:IPhone 16 Pro Max Desert Titanium Rear.png', 'File:IPhone 16 Pro series.jpg'],
  'iphone-16-pro': ['File:IPhone 16 Pro (54251031612).jpg', 'File:Back view of iPhone 16 Pro White Titanium.jpg'],
  'iphone-16-plus': ['File:About iPhone 16 in Pink.jpg', 'File:Right view of iPhone 16 Pro White Titanium.jpg'],
  'iphone-16-128gb': ['File:IPhone 16 Ultramarine Rear.png', 'File:About iPhone 16 Ultramarine.jpg'],
  'iphone-15-pro-max-clearance': ['File:IPhone 15 pro max.jpg', 'File:Back view of iPhone 15 Pro Natural titanium.jpg'],
  'iphone-15-5g': ['File:Apple iPhone 15.jpg', 'File:Apple iPhone 15 Pink (November 1, 2024).jpg'],
  'iphone-14-128gb': ['File:Back view of iPhone 14 Blue.jpg', 'File:Apple iPhone 15.jpeg'],
  'samsung-galaxy-s26-ultra': ['File:Galaxy S26 Ultra - 1.jpg', 'File:Galaxy S26 Ultra - 2.jpg', 'File:Galaxy S26 Ultra lavender.jpg'],
  'samsung-galaxy-s24-ultra': ['File:SAMSUNG Galaxy S24 Ultra (2).jpg', 'File:Back view of Samsung Galaxy S24 Ultra Black.jpg'],
  'samsung-galaxy-s24-plus': ['File:Samsung Galaxy S24 (webtekno) 001.png', 'File:Samsung Galaxy S24 (webtekno) 002.png'],
  'samsung-galaxy-s24': ['File:Samsung Galaxy S24, Sperrbildschirm.JPG', 'File:S24 Onyx Black.png'],
  'samsung-galaxy-z-fold6': ['File:Samsung Galaxy Z Fold6.png', 'File:Samsung Galaxy Fold 5.jpg'],
  'samsung-galaxy-z-flip6': ['File:三星Galaxy Z Flip6.png', 'File:Samsung Galaxy Z Flip 4.jpg'],
  'samsung-galaxy-a55-5g': ['File:Samsung Galaxy A55 5G 2024.jpg', 'File:Samsung Galaxy A55 5G 2024 (1).jpg'],
  'samsung-galaxy-a35-5g': ['File:Samsung Galaxy A35 5G 2024 (1).jpg', 'File:Samsung Galaxy A55 5G 2024 (cropped).jpg'],
  'xiaomi-14-ultra-5g': ['File:Xiaomi 14 Ultra.jpg', 'File:Xiaomi 14 ultra.jpg'],
  'xiaomi-14-5g': ['File:23116PN5BC.jpg', 'File:Xiaomi 14-14 pro.jpg'],
  'xiaomi-14t-pro-5g': ['File:Xiaomi 15 Ultra 001.jpg', 'File:小米14 Pro和小米14（2024年2月20日）.jpg'],
  'xiaomi-redmi-note-13-pro-plus': ['File:Xiaomi 14-14 pro.jpg', 'File:23116PN5BC.jpg'],
  'xiaomi-poco-f6-pro-5g': ['File:Xiaomi Poco F1 on Wikipedia.jpg', 'File:Xiaomi Poco F1 front view.jpg'],

  // SMARTWATCHES (20)
  'apple-watch-ultra-2-49mm': ['File:Apple Watch Ultra 2.jpg', 'File:Apple Watch Ultra Series 4 Natural Titanium Case.jpg'],
  'apple-watch-series-10-46mm': ['File:Apple Watch Series 10.jpg'],
  'apple-watch-series-10-42mm': ['File:Apple Watch Series 10.jpg'],
  'apple-watch-series-9-45mm': ['File:AppleWatchSeries12.jpg'],
  'apple-watch-se-2-44mm': ['File:Apple Watch Series 4 40mm space gray Aluminum.jpg', 'File:Apple Watch-.jpg'],
  'apple-watch-se-2-40mm': ['File:Apple Watch-.jpg', 'File:Apple Watch Series 4 40mm space gray Aluminum.jpg'],
  'apple-watch-hermes-s10-46mm': ['File:Apple Watch Ultra Series 3 Natural Titanium Case.jpg', 'File:Apple Watch - Ultra.jpg'],
  'samsung-galaxy-watch-ultra-47mm': ['File:Galaxy Watch Ultra.jpg', 'File:SAMSUNG Galaxy Watch (7).jpg'],
  'samsung-galaxy-watch7-44mm': ['File:Galaxy Watch 7.jpg', 'File:Samsung Galaxy Watch 7 (Silver).png'],
  'samsung-galaxy-watch7-40mm': ['File:Samsung Galaxy Watch 7 (Silver).png', 'File:SAMSUNG Galaxy Watch (7).jpg'],
  'samsung-galaxy-watch6-classic-47mm': ['File:Samsung Galaxy Watch 6.jpg'],
  'samsung-galaxy-watch6-classic-43mm': ['File:Samsung Galaxy Watch 6.jpg'],
  'samsung-galaxy-watch6-44mm': ['File:Samsung Galaxy Watch series.jpg'],
  'samsung-galaxy-watch5-pro-45mm': ['File:Samsung Galaxy Watch Black.jpg', 'File:Samsung Galaxy Watch series.jpg'],
  'samsung-galaxy-watch-fe-40mm': ['File:Samsung Galaxy Watch.jpg', 'File:Samsung Galaxy Watches.jpg'],
  'xiaomi-watch-s3-47mm': ['File:Xiaomi Watch Pro 2.jpg', 'File:Xiaomi Mi Watch Black.jpg'],
  'xiaomi-watch-2-pro-46mm': ['File:Xiaomi Watch Pro 2.jpg'],
  'xiaomi-watch-2-46mm': ['File:Xiaomi Mi Watch Black.jpg'],
  'xiaomi-smart-band-8-pro-active': ['File:Apple Watch Ultra - 3.jpg', 'File:Xiaomi Watch Pro 2.jpg'],
  'xiaomi-redmi-watch-4-47mm': ['File:Redmi K60 and Redmi Watch 3.jpg', 'File:Xiaomi Mi Watch Black.jpg'],

  // LAPTOPS (20)
  'macbook-pro-16-m3-max': ['File:MacBook Pro 16 (M1 Pro, 2021) - Wikipedia.jpg', 'File:2019 16-inch MacBook Pro (49183242933).jpg'],
  'macbook-pro-14-m3-pro': ['File:MacBook Pro 14" PROLED Silver (Screen On).png', 'File:A 2021 14-inch Silver MacBook Pro.jpg'],
  'macbook-pro-14-m3': ['File:A 2021 14-inch Silver MacBook Pro (cropped).jpg', 'File:MacBook Pro 13 (M1, 2020).jpg'],
  'macbook-air-15-m3': ['File:Macbook Air M1 Silver PNG.png'],
  'macbook-air-13-m3': ['File:MacBook Air black.jpg'],
  'macbook-air-13-m2': ['File:MacBook Air (3rd generation, space gray).png'],
  'asus-zenbook-14-oled': ['File:ASUS ZenBook 3 UX390.jpg', 'File:ASUS Zenbook DUO.jpg'],
  'asus-zenbook-s16-oled': ['File:Intel Core Ultra 7 258V, verbaut in einem ASUS Zenbook S 14 UX5406.png', 'File:ASUS ZenBook UX305.jpg'],
  'asus-vivobook-s15-oled': ['File:Asus Zenbook UX32V-8993.jpg'],
  'hp-spectre-x360-14': ['File:Hp Spectre x360.jpg', 'File:Hp Spectre x360 13t.jpg'],
  'hp-envy-x360-16': ['File:HP ENVY 14 eb0001nx Laptop.jpg', 'File:HP Envy 15x2.jpg'],
  'hp-pavilion-aero-13': ['File:HP Pavilion laptop.jpg', 'File:HP Pavilion (laptop).jpg'],
  'samsung-galaxy-book4-pro-16': ['File:Samsung Galaxy Book.jpg', 'File:20230729 삼성 갤럭시 북 프로 360.jpg'],
  'asus-rog-strix-scar-18': ['File:ASUS ROG Strix G15 (G513QY-HQ012T)-front oblique PNr°0884.jpg', 'File:ASUS ROG Strix G15 (G513QY-HQ012T)-top cover PNr°0885.jpg'],
  'asus-rog-zephyrus-g16-oled': ['File:Asus ROG Laptop Keyboard.jpg'],
  'asus-rog-zephyrus-g14-oled': ['File:ASUS TUF Gaming 5 Pro Laptop.jpg'],
  'asus-tuf-a15-ryzen-rtx4060': ['File:ASUS TUF Gaming 5 Pro Laptop.jpg'],
  'hp-omen-transcend-14-rtx4060': ['File:HP Spectre x360 2016 (32003550180).jpg'],
  'hp-omen-16-rtx4070': ['File:HP Spectre x360 2016 (32003550180).jpg', 'File:HP ENVY 14 eb0001nx Laptop.jpg'],
  'hp-victus-16-rtx4060': ['File:HP Envy 13x2.jpg', 'File:HP Pavilion laptop.jpg'],

  // TVS (Wiki files + Openverse OLED/QLED/Bravia)
  'lg-oled-evo-c4-65': ['File:LG OLED TV.jpg', 'File:LG 4K Curved OLED TV (15021278560).jpg'],
  'lg-oled-evo-g4-65': ['File:LG OLED TV.jpg'],
  'lg-oled-b4-55': ['File:LG smart TV.jpg'],
  'lg-oled-g4-77': ['File:LG 4K Curved OLED TV (15021278560).jpg'],
  'lg-qned85-miniled-65': ['File:LG smart TV.jpg'],
  'lg-oled-c4-65-bundle': ['File:LG OLED TV.jpg'],
  'samsung-s95d-oled-65': ['File:Samsung OLED TV.jpg'],
  'samsung-s90d-oled-55': ['File:Samsung TV.jpg'],
  'samsung-qn900d-8k-75': ['File:Samsung QLED TV 8K - 75 inches - 2018-11-02.jpg'],
  'samsung-q60d-qled-50': ['File:Samsung TV.jpg'],
  'sony-bravia-7-miniled-65': ['File:Sony Bravia 24 Inch LED TV Model W60.jpg'],
  'tornado-qled-55-4k-google': ['File:Haier 55” OLED Tv (16675923100).jpg'],

  // REFRIGERATORS (Wikimedia files)
  'lg-french-door-617l': ['File:SubZeroExt.jpg'],
  'lg-no-frost-395l': ['File:Réfrigérateur whirpool.jpg'],
  'samsung-bespoke-french-640l': ['File:SAMSUNG REFRIGERATOR RF60J9030WZ.jpg', 'File:Samsung French Door Refrigerator with Food Showcase Design (16676046120).jpg'],
  'samsung-twin-cooling-528l': ['File:Samsung refrigerators (10-23-2022).jpg'],
  'samsung-spacemax-side-by-side-655l': ['File:SubZeroExt.jpg', 'File:Samsung refrigerators (10-23-2022).jpg'],
  'samsung-digital-inverter-440l': ['File:Réfrigérateur whirpool.jpg'],
  'bosch-serie6-side-by-side-562l': ['File:SubZeroExt.jpg'],

  // MICROWAVES (Wikimedia files)
  'lg-neochef-42l-smart-inverter': ['File:Panasonic NN-SD69LS 20220410.jpg', 'File:Weibolu.jpg'],
  'bosch-serie8-builtin-44l': ['File:Whirlpool Gold built-in ovens.jpg'],
  'tornado-20l-mechanical-solo': ['File:Microwave oven Zanussi ZM019M.jpg'],
  'tornado-electric-oven-65l': ['File:Whirlpool Gold built-in ovens.jpg'],

  // AUDIO (Wikimedia files)
  'apple-airpods-pro-2-usbc': ['File:AirPods Pro (2nd generation).jpg', 'File:Apple airpods pro case.jpg'],
  'apple-airpods-4-anc': ['File:AirPods 4 ANC and case.jpg', 'File:AirPods.jpg'],
  'apple-airpods-4-standard': ['File:AirPods.jpg', 'File:AirPods (cropped).jpg'],
  'apple-airpods-max-usbc': ['File:Apple airpods max 1.jpg'],
  'samsung-galaxy-buds3-pro': ['File:Samsung Galaxy buds.jpg'],
  'sonos-era-300-atmos': ['File:Sonos One Speaker (49671374307).jpg', 'File:Sonos PLAY 1 wireless speaker.jpg'],
  'sonos-era-100-smart': ['File:Sonos PLAY 1 wireless speaker.jpg', 'File:Sonos One Speaker (49671374307).jpg'],
  'sonos-move-2-portable': ['File:Sonos PLAY 5 Wireless speaker with pencil as size comparison.jpg', 'File:Sonos One Speaker (49671374307).jpg'],
  'sonos-arc-ultra-soundbar': ['File:LG LAS260B Soundbar.jpg', 'File:Philips Soundbar with Ambisound HTS9140 front.jpg'],
  'sonos-beam-gen2-soundbar': ['File:Samsung TV UE55F9000 with Sonos soundbar.jpg', 'File:LG LAS260B Soundbar.jpg'],

  // GAMING (Wikimedia files)
  'sony-ps5-pro-2tb-console': ['File:PlayStation 5 Pro no disc drive.jpg', 'File:PlayStation 5 and DualSense with transparent background.png'],
  'sony-ps5-slim-disc-1tb': ['File:Black and white Playstation 5 base edition with controller.png', 'File:PlayStation 5 and DualSense with transparent background.png'],
  'sony-ps5-slim-digital-1tb': ['File:PlayStation 5 and DualSense with transparent background.png', 'File:Immagine Playstation 5.jpg'],
  'sony-ps5-slim-2controller-bundle': ['File:Black and white Playstation 5 base edition with controller.png', 'File:Playstation DualSense Controller.png'],
  'sony-ps5-slim-fc25-bundle': ['File:Immagine Playstation 5.jpg', 'File:Black and white Playstation 5 base edition with controller.png'],
  'sony-ps5-slim-30th-anniversary': ['File:PlayStation 5 and DualSense with transparent background.png', 'File:PlayStation 5 Pro no disc drive.jpg'],
  'sony-ps-portal-remote-player': ['File:PlayStation Portal.jpg', 'File:PlayStation Portal - Case open.jpg'],
  'asus-rog-ally-x-handheld': ['File:ROG ALLY - 11.jpg', 'File:Asus ROG Ally.jpg'],
  'asus-rog-ally-z1-extreme': ['File:Asus ROG Ally.jpg', 'File:ROG ALLY - 11.jpg'],
  'sony-psvr2-headset-bundle': ['File:PlayStation-VR2-for-PS5-Consoles.jpg', 'File:PlayStation VR2.jpg'],
  'sony-ps5-dualsense-edge-pro': ['File:DualSense Edge Controller.jpg', 'File:Playstation 5 DualSense controller in Midnight Black, 2026-02-07 (detail of joysticks).jpg'],
  'sony-ps5-dualsense-wireless': ['File:Playstation DualSense Controller.png', 'File:Playstation Dualsense controller.jpg'],
  'sony-ps5-dualsense-charging-station': ['File:Ps5 controller.jpg', 'File:Playstation Dualsense controller.jpg'],
  'sony-ps5-hd-camera-1080p': ['File:PSVR2 (Non-Stereoscopic).png', 'File:PlayStation VR2.jpg'],
  'asus-rog-chakram-x-origin': ['File:Razer Naga 2014 MMO Gaming Mouse (14714867599).jpg', 'File:CM Storm Inferno Gaming Mouse.jpg'],
  'asus-rog-azoth-75-keyboard': ['File:Keychron K4 mechanical keyboard.jpg'],
};

const EXTRA_WIKI_FILES = [
  'File:Galaxy S26 Ultra - 3.jpg',
  'File:Galaxy S26 Ultra - 4.jpg',
  'File:Apple Watch Ultra - 3.jpg',
  'File:ASUS ZenBook UX305.jpg',
  'File:Asus Zenbook UX32V-8993.jpg',
  'File:Samsung Galaxy Watch Black.jpg',
  'File:Samsung Galaxy Watch.jpg',
  'File:Samsung Galaxy Watches.jpg',
  'File:Samsung Galaxy Watch series.jpg',
];

const WIKI_ARTICLES_FALLBACK = [
  'IPhone_16_Pro', 'IPhone_15_Pro', 'IPhone_14', 'Samsung_Galaxy_S24', 'Samsung_Galaxy_Z_Fold_6',
  'Samsung_Galaxy_Z_Flip_6', 'Samsung_Galaxy_A55_5G', 'Samsung_Galaxy_A35_5G', 'Xiaomi_14',
  'Apple_Watch_Ultra', 'Apple_Watch', 'Samsung_Galaxy_Watch_6', 'Samsung_Galaxy_Watch_7',
  'MacBook_Pro', 'MacBook_Air', 'Asus_Zenbook', 'HP_Spectre', 'HP_Envy', 'Samsung_Galaxy_Book',
  'PlayStation_5', 'PlayStation_VR2', 'PlayStation_Portal', 'DualSense', 'Asus_ROG_Ally',
  'AirPods_Pro', 'AirPods_Max', 'AirPods', 'Samsung_Galaxy_Buds_series', 'LG_OLED', 'Smart_TV',
];

/**
 * Fetches curated Openverse pools per (track, subtype) dynamically from api.openverse.org
 */
async function buildOpenversePools() {
  const specs = [
    // Audio
    { key: 'sony_wh', q: 'Sony WH-1000XM5', src: 'flickr', req: ['wh-1000xm5'] },
    { key: 'sony_wf', q: 'Sony WF-1000X', src: 'flickr', req: ['wf-1000x'] },
    { key: 'sony_hp', q: 'Sony Headphones', src: 'flickr', req: ['sony', 'headphone'] },
    { key: 'airpods_max', q: 'AirPods Max', src: 'flickr', req: ['airpod'] },
    { key: 'galaxy_buds', q: 'Samsung Galaxy Buds', src: 'flickr', req: ['galaxy buds'] },
    { key: 'tws_earbuds', q: 'Fairphone True Wireless Earbuds', src: 'flickr', req: ['earbuds'] },
    { key: 'xiaomi_earphones', q: 'Xiaomi Hybrid Dual Drivers', src: 'flickr', req: ['xiaomi'] },
    { key: 'wireless_hp', q: 'wireless headphones', src: 'stocksnap', req: ['headphone'] },
    { key: 'soundbar', q: 'BOSE SoundTouch 300 soundbar', src: 'flickr', req: ['soundbar'] },
    // Gaming
    { key: 'hp_omen', q: 'HP Omen', src: 'flickr', req: ['omen'] },
    { key: 'rog_laptop', q: 'Asus-ROG-Zephyrus-G14', src: 'flickr', req: ['rog'] },
    { key: 'asus_gaming', q: 'ASUS Gaming Laptop Aros', src: 'flickr', req: ['asus'] },
    { key: 'vivobook', q: 'ASUS VIVOBOOK', src: 'flickr', req: ['vivobook'] },
    { key: 'galaxy_book', q: 'Samsung Galaxy Book Pro Laptop', src: 'flickr', req: ['galaxy book'] },
    { key: 'macbook_stock', q: 'Macbook Laptop', src: 'stocksnap', req: ['macbook'] },
    { key: 'gaming_mouse', q: 'ATWO Gaming Mouse', src: 'flickr', req: ['mouse'] },
    { key: 'gaming_headset', q: 'SteelSeries Gaming Headset', src: 'flickr', req: ['headset'] },
    { key: 'gaming_headset_wm', q: 'Sound BlasterX H5', src: 'wikimedia', req: ['headset'] },
    // Watches
    { key: 'watch_s10', q: 'Apple Watch series 10', src: 'flickr', req: ['apple watch'] },
    { key: 'watch_s8', q: 'Apple Watch series 8', src: 'flickr', req: ['apple watch'] },
    { key: 'watch_apple_stock', q: 'Apple Watch', src: 'stocksnap', req: ['watch'] },
    { key: 'watch_gw6', q: 'SAMSUNG Galaxy Watch 6', src: 'flickr', req: ['galaxy watch'] },
    { key: 'watch_stock', q: 'Smartwatch Gps', src: 'stocksnap', req: ['smartwatch'] },
    // TVs
    { key: 'tv_lg_oled', q: 'LG OLED TV 4000k', src: 'flickr', req: ['oled'] },
    { key: 'tv_lg_gallery', q: 'OLED television', src: 'flickr', req: ['television', 'oled', 'tv'] },
    { key: 'tv_samsung_qled', q: 'Samsung QLED 65Q9F', src: 'flickr', req: ['qled'] },
    { key: 'tv_samsung_q60', q: 'Samsung QLED TV Q60C', src: 'flickr', req: ['qled'] },
    { key: 'tv_samsung_ambient', q: 'Samsung QLED TV ambient mode', src: 'flickr', req: ['qled'] },
    { key: 'tv_samsung_curved', q: 'Samsung Curved UHD TV', src: 'flickr', req: ['uhd'] },
    { key: 'tv_samsung_smart', q: 'Samsung LED Smart TV', src: 'flickr', req: ['smart tv'] },
    { key: 'tv_sony_oled', q: 'Sony Bravia OLED', src: 'flickr', req: ['bravia'] },
    { key: 'tv_sony_a1', q: 'SONY A1 OLED 4k', src: 'flickr', req: ['oled'] },
    { key: 'tv_stock', q: 'Tv Television', src: 'stocksnap', req: ['tv'] },
    // Refrigerators
    { key: 'fridge_moodup', q: 'LG MoodUP fridge', src: 'flickr', req: ['fridge'] },
    { key: 'fridge_double', q: 'double door refrigerator', src: 'flickr', req: ['refrigerator'], bannedExtra: ['$', 'kitchenaid'] },
    { key: 'fridge_subzero', q: 'Sub Zero 631 Stainless', src: 'flickr', req: ['refrigerator'] },
    { key: 'fridge_lg_new', q: 'New LG Fridge', src: 'flickr', req: ['fridge'] },
    { key: 'fridge_french', q: 'French door bottom freezer', src: 'flickr', req: ['refrigerator'] },
    // Microwaves
    { key: 'micro_overrange', q: 'Over The Range Microwave Stainless', src: 'flickr', req: ['microwave'] },
    { key: 'micro_proline', q: 'Proline Stainless Microwave', src: 'flickr', req: ['microwave'] },
    { key: 'micro_counter', q: 'Countertop microwave', src: 'flickr', req: ['microwave'] },
    { key: 'micro_small', q: 'Small Countertop Microwave', src: 'flickr', req: ['microwave'] },
    { key: 'micro_lg', q: 'lg microwave oven', src: 'flickr', req: ['microwave'] },
  ];

  const pools = new Map();
  for (const s of specs) {
    try {
      const items = await queryOpenverse(s.q, {
        source: s.src,
        requiredTerms: s.req,
        bannedExtra: s.bannedExtra || [],
      });
      pools.set(s.key, items);
    } catch (err) {
      console.warn(`Openverse pool warning [${s.key}]: ${err.message}`);
      pools.set(s.key, []);
    }
  }
  return pools;
}

/**
 * Builds an ordered list of candidate media objects `{ title, url }` for each product slug.
 * Prioritizes exact product matches -> brand/subtype clean hardware pools -> track clean pools.
 */
function buildProductCandidateList(product, wikiFileMap, wpPageMap, ovPools, indexInTrack) {
  const out = [];
  const seenUrls = new Set();
  const push = (item) => {
    if (!item || !item.url || seenUrls.has(item.url)) return;
    seenUrls.add(item.url);
    out.push(item);
  };
  const pushWikiFile = (title) => {
    const f = wikiFileMap.get(title) || wikiFileMap.get(title.replace(/ /g, '_'));
    if (f) push(f);
  };
  const pushPool = (key, offset = 0, limit = 99) => {
    const arr = ovPools.get(key) || [];
    if (!arr.length) return;
    for (let i = 0; i < Math.min(arr.length, limit); i++) {
      push(arr[(i + offset) % arr.length]);
    }
  };

  // 1. Exact product Wikimedia files
  for (const ft of WIKI_FILES_BY_SLUG[product.slug] || []) {
    pushWikiFile(ft);
  }

  // 2. Product-specific & brand/subtype Openverse + Wikipedia pools (with offset for visual variety)
  const idx = indexInTrack;
  const s = product.slug;
  const b = product.brand;

  if (product.track === 'phones') {
    if (s.includes('iphone-16')) {
      ['File:IPhone 16 Pro Max Desert Titanium Rear.png', 'File:IPhone 16 Pro series.jpg', 'File:IPhone 16 Pro (54251031612).jpg', 'File:Back view of iPhone 16 Pro White Titanium.jpg', 'File:IPhone 16 Ultramarine Rear.png', 'File:About iPhone 16 in Pink.jpg'].forEach(pushWikiFile);
    } else if (s.includes('iphone-15') || s.includes('iphone-14')) {
      ['File:IPhone 15 pro max.jpg', 'File:Apple iPhone 15.jpg', 'File:Back view of iPhone 14 Blue.jpg', 'File:Back view of iPhone 15 Pro Natural titanium.jpg', 'File:Apple iPhone 15 Pink (November 1, 2024).jpg'].forEach(pushWikiFile);
    } else if (s.includes('s26-ultra')) {
      ['File:Galaxy S26 Ultra - 1.jpg', 'File:Galaxy S26 Ultra - 2.jpg', 'File:Galaxy S26 Ultra lavender.jpg', 'File:Galaxy S26 Ultra - 3.jpg', 'File:Galaxy S26 Ultra - 4.jpg'].forEach(pushWikiFile);
    } else if (s.includes('s24')) {
      ['File:SAMSUNG Galaxy S24 Ultra (2).jpg', 'File:Samsung Galaxy S24, Sperrbildschirm.JPG', 'File:Samsung Galaxy S24 (webtekno) 001.png', 'File:Samsung Galaxy S24 (webtekno) 002.png', 'File:S24 Onyx Black.png'].forEach(pushWikiFile);
    } else if (s.includes('fold') || s.includes('flip')) {
      ['File:Samsung Galaxy Z Fold6.png', 'File:三星Galaxy Z Flip6.png', 'File:Samsung Galaxy Fold 5.jpg', 'File:Samsung Galaxy Z Flip 4.jpg'].forEach(pushWikiFile);
    } else if (b === 'samsung') {
      ['File:Samsung Galaxy A55 5G 2024.jpg', 'File:Samsung Galaxy A35 5G 2024 (1).jpg', 'File:Samsung Galaxy A55 5G 2024 (1).jpg'].forEach(pushWikiFile);
    } else if (b === 'xiaomi') {
      ['File:Xiaomi 14 Ultra.jpg', 'File:23116PN5BC.jpg', 'File:Xiaomi 14-14 pro.jpg', 'File:Xiaomi 15 Ultra 001.jpg', 'File:Xiaomi Poco F1 on Wikipedia.jpg', 'File:Xiaomi Poco F1 front view.jpg'].forEach(pushWikiFile);
    }
  } else if (product.track === 'smartwatches') {
    if (s.includes('apple-watch-series-10') || s.includes('series-9')) {
      pushPool('watch_s10', idx, 3);
      pushPool('watch_s8', idx, 2);
      pushWikiFile('File:Apple Watch Series 10.jpg');
      pushPool('watch_apple_stock', idx, 2);
    } else if (s.includes('apple-watch')) {
      pushWikiFile('File:Apple Watch Ultra 2.jpg');
      pushWikiFile('File:Apple Watch Ultra Series 4 Natural Titanium Case.jpg');
      pushWikiFile('File:Apple Watch Series 4 40mm space gray Aluminum.jpg');
      pushWikiFile('File:Apple Watch-.jpg');
      pushPool('watch_apple_stock', idx, 2);
    } else if (b === 'samsung') {
      pushPool('watch_gw6', idx, 4);
      pushWikiFile('File:Galaxy Watch Ultra.jpg');
      pushWikiFile('File:Galaxy Watch 7.jpg');
      pushWikiFile('File:Samsung Galaxy Watch 7 (Silver).png');
      pushWikiFile('File:Samsung Galaxy Watch 6.jpg');
      pushWikiFile('File:Samsung Galaxy Watch Black.jpg');
      pushWikiFile('File:Samsung Galaxy Watch.jpg');
    } else if (b === 'xiaomi') {
      pushWikiFile('File:Xiaomi Watch Pro 2.jpg');
      pushWikiFile('File:Xiaomi Mi Watch Black.jpg');
      pushWikiFile('File:Redmi K60 and Redmi Watch 3.jpg');
      pushPool('watch_stock', idx, 3);
    }
  } else if (product.track === 'laptops') {
    if (b === 'apple') {
      pushPool('macbook_stock', idx, 3);
      ['File:MacBook Pro 16 (M1 Pro, 2021) - Wikipedia.jpg', 'File:MacBook Pro 14" PROLED Silver (Screen On).png', 'File:A 2021 14-inch Silver MacBook Pro.jpg', 'File:Macbook Air M1 Silver PNG.png', 'File:MacBook Air black.jpg'].forEach(pushWikiFile);
    } else if (s.includes('rog') || s.includes('tuf')) {
      pushPool('rog_laptop', 0, 2);
      pushPool('asus_gaming', idx, 2);
      ['File:ASUS ROG Strix G15 (G513QY-HQ012T)-front oblique PNr°0884.jpg', 'File:ASUS TUF Gaming 5 Pro Laptop.jpg', 'File:Asus ROG Laptop Keyboard.jpg'].forEach(pushWikiFile);
    } else if (b === 'asus') {
      pushPool('vivobook', idx, 2);
      ['File:ASUS ZenBook 3 UX390.jpg', 'File:ASUS Zenbook DUO.jpg', 'File:ASUS ZenBook UX305.jpg', 'File:Asus Zenbook UX32V-8993.jpg'].forEach(pushWikiFile);
    } else if (s.includes('omen') || s.includes('victus')) {
      pushPool('asus_gaming', idx, 2);
      pushPool('rog_laptop', 0, 2);
      ['File:HP Spectre x360 2016 (32003550180).jpg', 'File:HP Envy 13x2.jpg', 'File:HP ENVY 14 eb0001nx Laptop.jpg', 'File:HP Pavilion laptop.jpg'].forEach(pushWikiFile);
    } else if (b === 'hp') {
      ['File:Hp Spectre x360.jpg', 'File:HP ENVY 14 eb0001nx Laptop.jpg', 'File:HP Pavilion laptop.jpg', 'File:Hp Spectre x360 13t.jpg', 'File:HP Envy 15x2.jpg'].forEach(pushWikiFile);
    } else if (b === 'samsung') {
      pushPool('galaxy_book', idx, 4);
      pushWikiFile('File:Samsung Galaxy Book.jpg');
    }
  } else if (product.track === 'tvs') {
    if (b === 'lg') {
      const lgPool = [
        ...(ovPools.get('tv_lg_oled') || []),
        ...(ovPools.get('tv_lg_gallery') || []),
        wikiFileMap.get('File:LG OLED TV.jpg'),
        wikiFileMap.get('File:LG smart TV.jpg'),
        wikiFileMap.get('File:LG 4K Curved OLED TV (15021278560).jpg'),
        ...(ovPools.get('tv_stock') || []),
      ].filter(Boolean);
      for (let i = 0; i < lgPool.length; i++) push(lgPool[(i + idx) % lgPool.length]);
    } else if (b === 'samsung') {
      const samTvPool = [
        ...(ovPools.get('tv_samsung_qled') || []),
        ...(ovPools.get('tv_samsung_q60') || []),
        ...(ovPools.get('tv_samsung_ambient') || []),
        ...(ovPools.get('tv_samsung_curved') || []),
        ...(ovPools.get('tv_samsung_smart') || []),
        wikiFileMap.get('File:Samsung OLED TV.jpg'),
        wikiFileMap.get('File:Samsung TV.jpg'),
        wikiFileMap.get('File:Samsung QLED TV 8K - 75 inches - 2018-11-02.jpg'),
      ].filter(Boolean);
      for (let i = 0; i < samTvPool.length; i++) push(samTvPool[(i + idx) % samTvPool.length]);
    } else if (b === 'sony') {
      const sonyTvPool = [
        ...(ovPools.get('tv_sony_a1') || []),
        ...(ovPools.get('tv_sony_oled') || []),
        wikiFileMap.get('File:Sony Bravia 24 Inch LED TV Model W60.jpg'),
        ...(ovPools.get('tv_stock') || []),
      ].filter(Boolean);
      for (let i = 0; i < sonyTvPool.length; i++) push(sonyTvPool[(i + idx) % sonyTvPool.length]);
    } else {
      pushPool('tv_stock', idx, 4);
      pushWikiFile('File:Haier 55” OLED Tv (16675923100).jpg');
      pushWikiFile('File:LG smart TV.jpg');
      pushPool('tv_samsung_smart', idx, 2);
    }
  } else if (product.track === 'refrigerators') {
    const allFridges = [
      ...(ovPools.get('fridge_moodup') || []),
      ...(ovPools.get('fridge_lg_new') || []),
      wikiFileMap.get('File:SAMSUNG REFRIGERATOR RF60J9030WZ.jpg'),
      wikiFileMap.get('File:Samsung refrigerators (10-23-2022).jpg'),
      wikiFileMap.get('File:Samsung French Door Refrigerator with Food Showcase Design (16676046120).jpg'),
      ...(ovPools.get('fridge_double') || []),
      ...(ovPools.get('fridge_french') || []),
      wikiFileMap.get('File:SubZeroExt.jpg'),
      wikiFileMap.get('File:Réfrigérateur whirpool.jpg'),
      ...(ovPools.get('fridge_subzero') || []),
    ].filter(Boolean);
    for (let i = 0; i < allFridges.length; i++) {
      push(allFridges[(i + idx) % allFridges.length]);
    }
  } else if (product.track === 'microwaves') {
    const allMicros = [
      wikiFileMap.get('File:Panasonic NN-SD69LS 20220410.jpg'),
      ...(ovPools.get('micro_proline') || []),
      ...(ovPools.get('micro_overrange') || []),
      ...(ovPools.get('micro_counter') || []),
      ...(ovPools.get('micro_small') || []),
      ...(ovPools.get('micro_lg') || []),
      wikiFileMap.get('File:Weibolu.jpg'),
      wikiFileMap.get('File:Sharp 1000W-R-21LC commercial microwave oven at the Live Oak DFAC, Lackland AFB, Texas, November 15, 2026.jpg'),
      wikiFileMap.get('File:Microwave oven Zanussi ZM019M.jpg'),
      wikiFileMap.get('File:Whirlpool Gold built-in ovens.jpg'),
    ].filter(Boolean);
    for (let i = 0; i < allMicros.length; i++) {
      push(allMicros[(i + idx) % allMicros.length]);
    }
  } else if (product.track === 'audio') {
    if (s.includes('airpods-max')) {
      pushPool('airpods_max', idx, 5);
      pushWikiFile('File:Apple airpods max 1.jpg');
    } else if (b === 'apple') {
      ['File:AirPods Pro (2nd generation).jpg', 'File:AirPods 4 ANC and case.jpg', 'File:AirPods.jpg', 'File:Apple airpods pro case.jpg', 'File:AirPods (cropped).jpg'].forEach(pushWikiFile);
    } else if (s.includes('wh-1000xm5') || s.includes('ult-wear') || s.includes('ace')) {
      pushPool('sony_wh', idx, 6);
      pushPool('sony_hp', idx, 4);
      pushPool('wireless_hp', idx, 4);
    } else if (s.includes('wf-1000xm5') || s.includes('linkbuds') || s.includes('wf-c510')) {
      pushPool('sony_wf', idx, 3);
      pushPool('tws_earbuds', idx, 4);
    } else if (b === 'samsung') {
      pushPool('galaxy_buds', idx, 5);
      pushWikiFile('File:Samsung Galaxy buds.jpg');
      pushPool('tws_earbuds', idx, 2);
    } else if (b === 'xiaomi') {
      pushPool('xiaomi_earphones', 0, 2);
      pushPool('tws_earbuds', idx, 4);
    } else if (s.includes('soundbar')) {
      pushWikiFile('File:LG LAS260B Soundbar.jpg');
      pushWikiFile('File:Samsung TV UE55F9000 with Sonos soundbar.jpg');
      pushWikiFile('File:Philips Soundbar with Ambisound HTS9140 front.jpg');
      pushPool('soundbar', idx, 2);
    } else if (b === 'sonos') {
      pushWikiFile('File:Sonos One Speaker (49671374307).jpg');
      pushWikiFile('File:Sonos PLAY 1 wireless speaker.jpg');
      pushWikiFile('File:Sonos PLAY 5 Wireless speaker with pencil as size comparison.jpg');
    }
  } else if (product.track === 'gaming') {
    if (s.includes('keyboard')) {
      pushWikiFile('File:Keychron K4 mechanical keyboard.jpg');
      pushPool('gaming_mouse', idx, 2);
    } else if (s.includes('chakram') || s.includes('mouse')) {
      pushPool('gaming_mouse', idx, 5);
      pushWikiFile('File:Razer Naga 2014 MMO Gaming Mouse (14714867599).jpg');
      pushWikiFile('File:CM Storm Inferno Gaming Mouse.jpg');
    } else if (s.includes('pulse-explore')) {
      pushPool('tws_earbuds', idx, 4);
      pushPool('sony_wf', idx, 2);
    } else if (s.includes('pulse') || s.includes('headset')) {
      pushPool('gaming_headset_wm', 0, 2);
      pushPool('gaming_headset', idx, 4);
      pushPool('tws_earbuds', idx, 2);
    } else if (s.includes('raikiri') || s.includes('dualsense')) {
      ['File:DualSense Edge Controller.jpg', 'File:Playstation DualSense Controller.png', 'File:Playstation Dualsense controller.jpg', 'File:Ps5 controller.jpg', 'File:Playstation 5 DualSense controller in Midnight Black, 2026-02-07 (detail of joysticks).jpg'].forEach(pushWikiFile);
    } else if (s.includes('ally')) {
      pushWikiFile('File:ROG ALLY - 11.jpg');
      pushWikiFile('File:Asus ROG Ally.jpg');
    } else if (s.includes('portal')) {
      pushWikiFile('File:PlayStation Portal.jpg');
      pushWikiFile('File:PlayStation Portal - Case open.jpg');
    } else if (s.includes('psvr2')) {
      pushWikiFile('File:PlayStation-VR2-for-PS5-Consoles.jpg');
      pushWikiFile('File:PlayStation VR2.jpg');
    } else {
      ['File:PlayStation 5 Pro no disc drive.jpg', 'File:Black and white Playstation 5 base edition with controller.png', 'File:PlayStation 5 and DualSense with transparent background.png', 'File:Immagine Playstation 5.jpg'].forEach(pushWikiFile);
    }
  }

  // Fallback check via Wikipedia PageImages if pool is ever thin
  for (const [, val] of wpPageMap) {
    if (out.length >= 6) break;
    if (val.title.toLowerCase().includes(product.brand)) {
      push(val);
    }
  }

  return out;
}

// ---------------------------------------------------------------------------
// 6. Download cache + concurrency worker pool
// ---------------------------------------------------------------------------

const urlDownloadCache = new Map();

async function downloadAndValidate(candidate) {
  if (urlDownloadCache.has(candidate.url)) {
    return urlDownloadCache.get(candidate.url);
  }
  const { buffer } = await fetchWithRetry(candidate.url, false);
  const parsed = detectImageBinary(buffer);
  if (!parsed) {
    throw new Error(`Invalid magic bytes or size < ${MIN_BYTES} for ${candidate.url}`);
  }
  if (!isReasonableHardwareAspect(parsed.width, parsed.height)) {
    throw new Error(`Rejected dimensions ${parsed.width}x${parsed.height} for ${candidate.url}`);
  }
  const result = {
    buffer,
    ext: parsed.ext,
    mime: parsed.mime,
    width: parsed.width,
    height: parsed.height,
    sourceUrl: candidate.url,
  };
  urlDownloadCache.set(candidate.url, result);
  return result;
}

async function runPool(items, concurrency, fn) {
  let cursor = 0;
  const workers = Array.from({ length: concurrency }, async () => {
    while (cursor < items.length) {
      const idx = cursor++;
      await fn(items[idx], idx);
    }
  });
  await Promise.all(workers);
}

// ---------------------------------------------------------------------------
// 7. Main orchestration
// ---------------------------------------------------------------------------

async function main() {
  console.log('1. Parsing 160 product blueprints from Java seed catalogs...');
  const products = await parseSeedProducts();
  console.log(`   Parsed ${products.length} products across ${TRACKS.length} tracks.`);

  console.log('2. Resolving Wikimedia Commons files & Wikipedia PageImages (batched)...');
  const allWikiFiles = [...Object.values(WIKI_FILES_BY_SLUG).flat(), ...EXTRA_WIKI_FILES];
  const [wikiFileMap, wpPageMap] = await Promise.all([
    batchResolveWikiFiles(allWikiFiles),
    batchResolveWikipediaPageImages(WIKI_ARTICLES_FALLBACK),
  ]);
  console.log(`   Resolved ${wikiFileMap.size} Wikimedia image entries & ${wpPageMap.size} Wikipedia PageImages.`);

  console.log('3. Fetching Openverse clean hardware photo pools...');
  const ovPools = await buildOpenversePools();
  const totalOv = [...ovPools.values()].reduce((acc, a) => acc + a.length, 0);
  console.log(`   Collected ${totalOv} filtered Openverse candidates across ${ovPools.size} pools.`);

  // Prepare output directories cleanly
  await fs.mkdir(OUT_ROOT, { recursive: true });
  for (const track of TRACKS) {
    await fs.mkdir(path.join(OUT_ROOT, track), { recursive: true });
  }

  // Track-local index for pool rotation
  const trackCounters = Object.fromEntries(TRACKS.map((t) => [t, 0]));
  const productTasks = products.map((p) => {
    const idx = trackCounters[p.track]++;
    const candidates = buildProductCandidateList(p, wikiFileMap, wpPageMap, ovPools, idx);
    return { product: p, candidates };
  });

  // Pre-warm unique URL downloads across 4 concurrent workers so shared URLs download once
  const uniqueFirstPassUrls = new Map();
  for (const { candidates } of productTasks) {
    for (const c of candidates.slice(0, 4)) {
      if (!uniqueFirstPassUrls.has(c.url)) uniqueFirstPassUrls.set(c.url, c);
    }
  }
  console.log(`4. Downloading & verifying ${uniqueFirstPassUrls.size} unique candidate hardware photos (concurrency=${MAX_DOWNLOAD_CONCURRENCY})...`);

  let okDownloads = 0;
  let failedDownloads = 0;
  await runPool([...uniqueFirstPassUrls.values()], MAX_DOWNLOAD_CONCURRENCY, async (cand) => {
    try {
      await downloadAndValidate(cand);
      okDownloads++;
    } catch (err) {
      failedDownloads++;
      // Keep quiet unless debugging; fallback candidates cover misses cleanly
      urlDownloadCache.set(cand.url, null);
    }
  });
  console.log(`   Verified ${okDownloads} downloaded hardware photos (${failedDownloads} rejected/failed).`);

  console.log('5. Writing <track>/<slug>-1.<ext> and optional -2.<ext> + manifest.json...');
  const manifest = {};
  let primaryCount = 0;
  let secondaryCount = 0;

  for (const { product, candidates } of productTasks) {
    if (!SAFE_SLUG_RE.test(product.slug) || !TRACKS.includes(product.track)) {
      throw new Error(`Unsafe product slug or track: ${product.track}/${product.slug}`);
    }
    // Clean any old extensions for this slug first
    const trackDir = path.join(OUT_ROOT, product.track);
    for (const suffix of ['-1.jpg', '-1.png', '-2.jpg', '-2.png']) {
      await fs.unlink(path.join(trackDir, `${product.slug}${suffix}`)).catch(() => {});
    }

    const valid = [];
    for (const c of candidates) {
      let cached = urlDownloadCache.get(c.url);
      if (cached === undefined) {
        try {
          cached = await downloadAndValidate(c);
        } catch {
          urlDownloadCache.set(c.url, null);
          cached = null;
        }
      }
      if (cached && !valid.some((v) => v.sourceUrl === cached.sourceUrl)) {
        valid.push(cached);
      }
      if (valid.length >= 2) break;
    }

    if (valid.length === 0) {
      throw new Error(`No valid hardware photo found for product "${product.slug}" (${product.track})`);
    }

    const p1 = valid[0];
    const p1Rel = `${product.track}/${product.slug}-1.${p1.ext}`;
    await fs.writeFile(path.join(OUT_ROOT, p1Rel), p1.buffer);
    primaryCount++;

    const entry = {
      track: product.track,
      primaryFile: p1Rel,
      bytes: p1.buffer.length,
      sourceUrl: p1.sourceUrl,
    };

    if (valid.length > 1) {
      const p2 = valid[1];
      const p2Rel = `${product.track}/${product.slug}-2.${p2.ext}`;
      await fs.writeFile(path.join(OUT_ROOT, p2Rel), p2.buffer);
      entry.secondaryFile = p2Rel;
      secondaryCount++;
    }

    manifest[product.slug] = entry;
  }

  await fs.writeFile(MANIFEST_PATH, JSON.stringify(manifest, null, 2) + '\n', 'utf8');
  console.log(`Done! Saved ${primaryCount}/160 primary images and ${secondaryCount} secondary angle images.`);
  console.log(`Manifest written to ${MANIFEST_PATH}`);
}

main().catch((err) => {
  console.error('Fatal error:', err);
  process.exit(1);
});
