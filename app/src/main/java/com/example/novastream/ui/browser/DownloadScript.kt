package com.example.novastream.ui.browser

import org.json.JSONObject

/** Nom sous lequel la page voit le pont vers l'application (`window.NovaDownload.request(...)`). */
const val DOWNLOAD_BRIDGE_NAME = "NovaDownload"

/**
 * Début d'un message de secours que le script écrit dans la console de la page quand le pont n'est pas disponible
 * (voir [DownloadBridge.accept]). Même confiance que le pont : la page n'est jamais crue sur parole.
 */
const val DOWNLOAD_CONSOLE_PREFIX = "NOVA_DL:"

/**
 * Le script du bouton de téléchargement, avec le texte de l'info-bulle dans la langue de l'application.
 * Il n'est jamais lancé sur YouTube (l'application ne l'injecte pas, et le script se retire de lui-même).
 */
fun downloadButtonsScript(label: String): String =
    DOWNLOAD_BUTTONS_SCRIPT.replace("__NOVA_LABEL__", JSONObject.quote(label.take(40)))

/**
 * Script du bouton de téléchargement du navigateur intégré (hors YouTube). Il pose un bouton rond, rouge profond, en bas à
 * droite de chaque image, vidéo, son et lien vers un fichier visibles à l'écran. Un appui envoie à l'application la liste des
 * versions du fichier que la page expose (adresses, libellés de qualité, affiche) ; l'application demande alors la
 * confirmation de la personne avant tout téléchargement.
 *
 * Ce que le script ne fait pas : il ne lit pas ce qui est saisi dans la page, il n'envoie rien sur le réseau, il ne
 * modifie pas les éléments de la page et il ne télécharge rien tout seul.
 *
 * Il est écrit pour ne dépendre d'aucun point fragile du WebView d'un téléphone :
 *  - il est lancé plusieurs fois (au début du document dans tous les cadres quand le WebView le permet, puis après le
 *    chargement) et ne s'installe qu'une fois par page ;
 *  - il ne s'arrête jamais en silence : le pont vers l'application est cherché au moment de l'appui, avec un message de
 *    secours dans la console si le pont manque ;
 *  - il n'utilise ni requestAnimationFrame ni IntersectionObserver (ils ne tournent pas quand le WebView se croit caché) :
 *    des minuteries et la position réelle des éléments suffisent ;
 *  - ses styles sont posés élément par élément (jamais bloqués par la politique de sécurité d'un site) ;
 *  - la taille et la place des boutons tiennent compte du zoom de la page (pages « bureau » réduites, pincement).
 */
private const val DOWNLOAD_BUTTONS_SCRIPT: String = """
(function () {
  'use strict';

  // ----- Garde : une seule installation par page (le script est lancé à plusieurs moments) -----
  try {
    if (window.__novaDownloads) { return; }
    var protocol = String(location.protocol || '');
    if (protocol !== 'http:' && protocol !== 'https:') { return; }
    var hostName = String(location.hostname || '').toLowerCase();
    var pathName = String(location.pathname || '').toLowerCase();
    var authRoute = /(^|\/)(login|log-in|signin|sign-in|signup|sign-up|register|registration|inscription|connexion|auth|oauth|authenticate|authentication|forgot-password|password-reset|reset-password|recover|recovery|mot-de-passe-oublie)(\/|$)/i.test(pathName);
    var passwordForm = !!document.querySelector('input[type="password"], input[autocomplete="current-password"], input[autocomplete="new-password"]');
    if (authRoute || passwordForm) { return; }
    if (/(^|\.)(youtube\.com|youtu\.be|youtube-nocookie\.com|googlevideo\.com|ytimg\.com|ggpht\.com|facebook\.com|fb\.watch|fb\.com|fbcdn\.net|fbsbx\.com|fbsbx\.net|messenger\.com|m\.me)$/.test(hostName)) { return; }
    window.__novaDownloads = true;
  } catch (guardError) { return; }

  try {
    boot();
  } catch (bootError) {
    // L'installation a échoué : on libère la place pour que le lancement suivant réessaie.
    try { window.__novaDownloads = false; } catch (ignored) { }
  }

  function boot() {
    var LABEL = __NOVA_LABEL__;
    var DEEP_RED = '#B71C1C';
    var SHADOW = '0 3px 12px rgba(0,0,0,.45)';
    var SIZE = 44;          // diamètre à l'écran, en pixels indépendants de la densité
    var MARGIN = 8;
    var MAX_BUTTONS = 40;
    var MAX_TRACKED = 600;
    var MAX_ITEMS = 12;
    var SVG_NS = 'http://www.w3.org/2000/svg';
    var IS_TOP = (window.top === window);
    var SELECTOR = 'img,video,audio,a[href],a[download],embed[src],object[data],iframe[src]';

    var EXT = /\.(mp4|m4v|mkv|webm|avi|mov|wmv|flv|3gp|3g2|mpg|mpeg|ogv|mp3|m4a|aac|wav|flac|ogg|oga|opus|wma|amr|mka|jpg|jpeg|png|gif|webp|bmp|svg|avif|heic|heif|pdf|docx?|xlsx?|pptx?|odt|ods|odp|txt|rtf|csv|epub|mobi|zip|rar|7z|tar|gz|tgz|bz2|xz|iso|apk|xapk|apks)$/i;
    var IMAGE_EXT = /\.(jpe?g|png|gif|webp|bmp|avif|heic|heif)$/i;
    // Lien dont le texte dit « Télécharger » / « Download »… (les noms au pluriel et « téléchargement » ne comptent pas).
    var DL_LATIN = /\b(t.l.charger|download|descargar|baixar|scarica|herunterladen|indir|unduh)\b/i;
    var DL_OTHER = /(\u0441\u043a\u0430\u0447\u0430\u0442\u044c|\u0437\u0430\u0433\u0440\u0443\u0437\u0438\u0442\u044c|\u4e0b\u8f7d|\u4e0b\u8f09|\u30c0\u30a6\u30f3\u30ed\u30fc\u30c9|\ub2e4\uc6b4\ub85c\ub4dc|\u062a\u062d\u0645\u064a\u0644|\u062a\u0646\u0632\u064a\u0644)/;
    var HREF_PATH = /\/(download|downloads|dl|attachments?|getfile|get-file|force-download)(\/|$)|\/(download|dl|getfile)\.(php|aspx?|jsp|cgi)$/i;
    var HREF_QUERY = /[?&](download|dl|attachment|export)=/i;
    var STORE_HOST = /(^|\.)(play\.google\.com|market\.android\.com|apps\.apple\.com|itunes\.apple\.com|appgallery\.huawei\.com|galaxystore\.samsung\.com|apps\.microsoft\.com)$/;
    var NOT_WEB = /^(javascript|mailto|tel|sms|intent|market|whatsapp|fb|tg|data|about):/i;

    var REDUCED_MOTION = false;
    try { REDUCED_MOTION = !!(window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches); } catch (motionError) { }

    // ----- Petits outils -----
    function abs(url) {
      try { return new URL(String(url), document.baseURI).href; } catch (e) { return ''; }
    }
    function pathOf(url) { return String(url || '').split('#')[0].split('?')[0]; }
    function parts(full) {
      try {
        var u = new URL(full);
        return { host: u.hostname.toLowerCase(), path: u.pathname, search: u.search };
      } catch (e) {
        return { host: '', path: pathOf(full), search: '' };
      }
    }
    function connected(node) {
      try { if (typeof node.isConnected === 'boolean') { return node.isConnected; } } catch (e) { }
      return !!(document.documentElement && document.documentElement.contains(node));
    }
    // Ensemble d'éléments : WeakSet si le navigateur le permet (une page peut le remplacer), sinon une simple liste.
    function makeSet() {
      var weak = null;
      try {
        weak = new WeakSet();
        var probe = {};
        weak.add(probe);
        if (!weak.has(probe)) { weak = null; }
      } catch (e) { weak = null; }
      var list = [];
      return {
        has: function (key) { return weak ? weak.has(key) : list.indexOf(key) >= 0; },
        add: function (key) { if (weak) { weak.add(key); } else if (list.indexOf(key) < 0) { list.push(key); } },
        remove: function (key) {
          if (weak) { weak['delete'](key); return; }
          var at = list.indexOf(key);
          if (at >= 0) { list.splice(at, 1); }
        }
      };
    }
    function firstAttr(node, names) {
      for (var i = 0; i < names.length; i++) {
        var value = node.getAttribute(names[i]);
        if (value) { return value; }
      }
      return '';
    }
    // Libellé de qualité d'une version : « 720 », « HD »… Le titre d'une balise <source> en tient lieu chez certains lecteurs ;
    // celui d'une balise <video> ou <audio> est le titre du contenu, pas une qualité.
    function labelOf(node, withTitle) {
      var names = ['data-quality', 'data-res', 'data-height', 'res', 'size', 'label', 'data-label'];
      if (withTitle) { names.push('title'); }
      return firstAttr(node, names);
    }
    function animate(node, frames, options) {
      if (REDUCED_MOTION || !node.animate) { return null; }
      try { return node.animate(frames, options); } catch (e) { return null; }
    }

    // ----- Zone réellement visible, et zoom -----
    // Les positions des éléments (getBoundingClientRect) sont celles de la fenêtre de mise en page ; ce que la personne voit
    // est la fenêtre visuelle, plus petite quand on a zoomé et plus grande quand une page « bureau » est réduite.
    function viewport() {
      var vv = window.visualViewport;
      var scale = 1;
      var left = 0;
      var top = 0;
      var width = window.innerWidth;
      var height = window.innerHeight;
      if (vv && vv.width > 0 && vv.height > 0) {
        scale = vv.scale > 0 ? vv.scale : 1;
        left = vv.offsetLeft || 0;
        top = vv.offsetTop || 0;
        width = vv.width;
        height = vv.height;
      }
      if (!(width > 0 && height > 0)) {
        var root = document.documentElement;
        width = (root && root.clientWidth) || 0;
        height = (root && root.clientHeight) || 0;
      }
      scale = Math.min(Math.max(scale, 0.2), 6);
      return { l: left, t: top, r: left + width, b: top + height, s: scale };
    }

    // ----- Conteneur des boutons : isolé de la page (shadow DOM), placé à côté de la page -----
    var host = null;
    var layer = null;
    function mount() {
      var parent = document.documentElement;
      if (!parent) { return false; }
      if (host && connected(host)) { return true; }
      if (!host) {
        host = document.createElement('div');
        host.setAttribute('data-nova-downloads', '');
        host.style.cssText = 'all:initial;position:fixed;left:0;top:0;width:0;height:0;overflow:visible;z-index:2147483647;pointer-events:none;';
        try {
          layer = host.attachShadow({ mode: 'closed' });
        } catch (shadowError) {
          layer = host;
        }
      }
      parent.appendChild(host);
      return true;
    }

    // ----- Quels éléments reçoivent un bouton -----
    function isFileLink(a) {
      var raw = a.getAttribute('href') || '';
      if (!raw || raw.charAt(0) === '#' || NOT_WEB.test(raw)) { return false; }
      var named = a.hasAttribute('download');
      var wraps = false;
      try { wraps = !!a.querySelector('img,video,picture'); } catch (e) { }
      if (wraps && !named) { return false; }       // l'image ou la vidéo du lien a son propre bouton
      if (named) { return true; }
      var full = abs(raw);
      if (!/^https?:/i.test(full)) { return false; }
      var p = parts(full);
      if (EXT.test(p.path)) { return true; }
      var type = a.getAttribute('type') || '';
      if (/^(video|audio)\//i.test(type) || /^application\/(pdf|zip|octet-stream|x-|vnd\.|msword|epub)/i.test(type)) { return true; }
      if (STORE_HOST.test(p.host)) { return false; }
      if (HREF_PATH.test(p.path) || HREF_QUERY.test(p.search)) { return true; }
      var text = String(a.getAttribute('aria-label') || a.getAttribute('title') || a.textContent || '').replace(/\s+/g, ' ').trim();
      return text.length > 0 && text.length <= 40 && (DL_LATIN.test(text) || DL_OTHER.test(text));
    }
    function isCandidate(el) {
      var tag = el.tagName;
      if (tag === 'VIDEO' || tag === 'AUDIO' || tag === 'IMG') { return true; }
      if (tag === 'A') { return isFileLink(el); }
      if (tag === 'EMBED') { return EXT.test(pathOf(el.getAttribute('src'))); }
      if (tag === 'OBJECT') { return EXT.test(pathOf(el.getAttribute('data'))); }
      if (tag === 'IFRAME') { return EXT.test(pathOf(el.getAttribute('src'))); }
      return false;
    }
    // Fichier « sûr » : vidéo, son, document intégré, ou lien dont l'adresse ou la balise dit clairement que c'est un fichier.
    // Les images et les liens devinés d'après leur texte (« Télécharger ») n'en font pas partie : ils reçoivent leur bouton
    // quand ils sont à l'écran, mais n'appellent pas le bouton flottant de l'application quand on est loin d'eux.
    function isStrong(el) {
      var tag = el.tagName;
      if (tag === 'IMG') { return false; }
      if (tag !== 'A') { return true; }
      if (el.hasAttribute('download')) { return true; }
      var type = el.getAttribute('type') || '';
      if (/^(video|audio)\//i.test(type) || /^application\/(pdf|zip|octet-stream|x-|vnd\.|msword|epub)/i.test(type)) { return true; }
      return EXT.test(parts(abs(el.getAttribute('href') || '')).path);
    }
    // Assez grand pour être un vrai contenu (pas une icône, un pixel de suivi ou un lien invisible).
    function sizeOk(el, rect) {
      if (rect.width < 1 || rect.height < 1) { return false; }
      var tag = el.tagName;
      if (tag === 'IMG') {
        var src = el.currentSrc || el.src || '';
        return rect.width >= 120 && rect.height >= 90 && src.indexOf('data:') !== 0;
      }
      if (tag === 'VIDEO' || tag === 'AUDIO') { return rect.width >= 120 && rect.height >= 40; }
      if (tag === 'EMBED' || tag === 'OBJECT' || tag === 'IFRAME') { return rect.width >= 120 && rect.height >= 90; }
      return true;
    }
    function displayed(el) {
      var style = window.getComputedStyle(el);
      return style.visibility !== 'hidden' && style.display !== 'none' && style.opacity !== '0';
    }

    // ----- Éléments suivis -----
    var records = [];            // { el, btn, strong }
    var seen = makeSet();        // éléments déjà suivis
    var rejected = makeSet();    // liens examinés et refusés (réexaminés de temps en temps)
    var scans = 0;

    function gather(rootNode, out) {
      var list;
      try { list = rootNode.querySelectorAll(SELECTOR); } catch (e) { return; }
      for (var i = 0; i < list.length && out.length < 12000; i++) { out.push(list[i]); }
    }
    // Sites faits de composants Web : on regarde aussi dans leurs shadow DOM ouverts.
    function gatherShadows(rootNode, out, depth, budget) {
      if (depth > 3) { return; }
      var all;
      try { all = rootNode.querySelectorAll('*'); } catch (e) { return; }
      for (var i = 0; i < all.length && budget.left > 0; i++) {
        budget.left--;
        var inner = all[i].shadowRoot;
        if (inner) {
          gather(inner, out);
          gatherShadows(inner, out, depth + 1, budget);
        }
      }
    }
    function dropButton(rec) {
      if (rec.btn) {
        try { layer.removeChild(rec.btn); } catch (e) { }
        rec.btn = null;
      }
    }
    // Oublie ce qui a disparu de la page, et, si la liste est pleine, ce qui est très loin de l'écran.
    function prune() {
      var vp = viewport();
      var span = vp.b - vp.t;
      var crowded = records.length > MAX_TRACKED * 0.85;
      var keep = [];
      for (var i = 0; i < records.length; i++) {
        var rec = records[i];
        var drop = !connected(rec.el);
        if (!drop && crowded) {
          var rect = rec.el.getBoundingClientRect();
          drop = rect.bottom < vp.t - 3 * span || rect.top > vp.b + 3 * span;
        }
        if (drop) {
          dropButton(rec);
          seen.remove(rec.el);
        } else {
          keep.push(rec);
        }
      }
      records = keep;
    }
    function isAuthenticationDocument() {
      try {
        var path = String(location.pathname || '').toLowerCase();
        if (/(^|\/)(login|log-in|signin|sign-in|signup|sign-up|register|registration|inscription|connexion|auth|oauth|authenticate|authentication|forgot-password|password-reset|reset-password|recover|recovery|mot-de-passe-oublie)(\/|$)/i.test(path)) return true;
        return !!document.querySelector('input[type="password"], input[autocomplete="current-password"], input[autocomplete="new-password"]');
      } catch (e) { return false; }
    }
    function scan() {
      if (isAuthenticationDocument()) {
        for (var j = 0; j < records.length; j++) { dropButton(records[j]); }
        return;
      }
      scans++;
      if (scans % 12 === 1) { rejected = makeSet(); }
      var nodes = [];
      gather(document, nodes);
      if (scans % 3 === 1) { gatherShadows(document, nodes, 0, { left: 6000 }); }
      prune();
      for (var i = 0; i < nodes.length && records.length < MAX_TRACKED; i++) {
        var node = nodes[i];
        if (seen.has(node) || rejected.has(node)) { continue; }
        if (isCandidate(node)) {
          seen.add(node);
          var strong = false;
          try { strong = isStrong(node); } catch (strongError) { }
          records.push({ el: node, btn: null, strong: strong });
        } else {
          rejected.add(node);
        }
      }
    }

    // ----- Ce qui est envoyé à l'application quand on appuie -----
    function describe(el) {
      var tag = el.tagName;
      var items = [];
      var title = '';
      var poster = '';
      var duration = 0;
      var kind = 'file';
      function add(url, label, type, itemKind) {
        if (!url || items.length >= MAX_ITEMS) { return; }
        var full = abs(url);
        if (full) { items.push({ url: full, label: String(label || ''), type: String(type || ''), kind: itemKind }); }
      }
      if (tag === 'VIDEO' || tag === 'AUDIO') {
        kind = tag === 'VIDEO' ? 'video' : 'audio';
        add(el.currentSrc || el.getAttribute('src'), labelOf(el, false), '', kind);
        var sources = el.querySelectorAll('source');
        for (var i = 0; i < sources.length; i++) {
          add(sources[i].getAttribute('src'), labelOf(sources[i], true), sources[i].getAttribute('type'), kind);
        }
        if (tag === 'VIDEO') { poster = el.poster || ''; }
        if (isFinite(el.duration)) { duration = el.duration; }
        title = el.getAttribute('title') || el.getAttribute('aria-label') || '';
      } else if (tag === 'IMG') {
        kind = 'image';
        var shown = el.currentSrc || el.src;
        add(shown, el.naturalWidth ? el.naturalWidth + ' px' : '', '', 'image');
        var best = '';
        var bestWidth = 0;
        String(el.getAttribute('srcset') || '').split(',').forEach(function (part) {
          var pieces = part.trim().split(/\s+/);
          var width = parseFloat(pieces[1] || '0') || 0;
          if (pieces[0] && width > bestWidth) { best = pieces[0]; bestWidth = width; }
        });
        if (best) { add(best, bestWidth + ' px', '', 'image'); }
        var link = el.closest ? el.closest('a[href]') : null;
        if (link && (IMAGE_EXT.test(pathOf(link.getAttribute('href'))) || link.hasAttribute('download'))) {
          add(link.getAttribute('href'), 'Original', '', 'image');
        }
        title = el.getAttribute('alt') || el.getAttribute('title') || '';
      } else if (tag === 'EMBED') {
        add(el.getAttribute('src'), '', el.getAttribute('type'), 'file');
        title = el.getAttribute('title') || '';
      } else if (tag === 'OBJECT') {
        add(el.getAttribute('data'), '', el.getAttribute('type'), 'file');
        title = el.getAttribute('title') || '';
      } else if (tag === 'IFRAME') {
        add(el.getAttribute('src'), '', '', 'file');
        title = el.getAttribute('title') || '';
      } else {
        var named = el.getAttribute('download');
        add(el.getAttribute('href'), '', el.getAttribute('type'), 'file');
        title = (named && named !== 'download' ? named : '') || String(el.textContent || '').replace(/\s+/g, ' ').trim().slice(0, 120) || el.getAttribute('title') || '';
      }
      return {
        v: 1,
        kind: kind,
        title: String(title).slice(0, 200),
        pageTitle: String(document.title || '').slice(0, 200),
        poster: poster ? abs(poster) : '',
        duration: duration,
        items: items
      };
    }
    function toJson(value) {
      var saved;
      var patched = false;
      try {
        saved = Array.prototype.toJSON;     // certaines vieilles bibliothèques de sites le définissent et faussent JSON.stringify
        if (typeof saved === 'function') { Array.prototype.toJSON = undefined; patched = true; }
      } catch (e) { }
      try {
        return JSON.stringify(value);
      } catch (e2) {
        return '';
      } finally {
        if (patched) { try { Array.prototype.toJSON = saved; } catch (e3) { } }
      }
    }
    // Le pont est cherché au moment de l'envoi (il peut arriver après le script) ; sans lui, message de secours dans la console.
    function send(payload) {
      var json = toJson(payload);
      if (!json) { return; }
      try {
        var bridge = window.NovaDownload;
        if (bridge && bridge.request) { bridge.request(json); return; }
      } catch (bridgeError) { }
      try { console.log('NOVA_DL:' + json); } catch (consoleError) { }
    }
    // Annonce à l'application (page principale seulement) : quand les nombres changent, et de toute façon toutes les 3 secondes
    // (l'application remet ses compteurs à zéro au début de chaque page ; ce rappel les corrige si l'annonce est arrivée avant).
    var lastReport = '';
    var lastReportAt = 0;
    function report(files, shownCount) {
      if (!IS_TOP) { return; }
      var key = files + '/' + shownCount;
      var now = Date.now();
      if (key === lastReport && now - lastReportAt < 3000) { return; }
      lastReport = key;
      lastReportAt = now;
      try { if (window.NovaDownload && window.NovaDownload.status) { window.NovaDownload.status(files, shownCount); } } catch (e) { }
    }

    // ----- Le bouton : rond, rouge profond, animation de clic -----
    var BTN_CSS = 'all:initial;box-sizing:border-box;position:fixed;display:flex;align-items:center;justify-content:center;overflow:hidden;' +
      'border-radius:50%;background:' + DEEP_RED + ';box-shadow:' + SHADOW + ';cursor:pointer;pointer-events:auto;touch-action:manipulation;' +
      '-webkit-tap-highlight-color:transparent;-webkit-user-select:none;user-select:none;z-index:2147483647;opacity:.97;';

    function makeIcon() {
      var svg = document.createElementNS(SVG_NS, 'svg');
      svg.setAttribute('viewBox', '0 0 24 24');
      svg.setAttribute('fill', 'none');
      svg.setAttribute('stroke', '#ffffff');
      svg.setAttribute('stroke-width', '2.4');
      svg.setAttribute('stroke-linecap', 'round');
      svg.setAttribute('stroke-linejoin', 'round');
      svg.style.cssText = 'display:block;width:50%;height:50%;pointer-events:none;overflow:visible;';
      ['M12 4v11', 'M7 11l5 5 5-5', 'M5 20h14'].forEach(function (d) {
        var path = document.createElementNS(SVG_NS, 'path');
        path.setAttribute('d', d);
        svg.appendChild(path);
      });
      return svg;
    }

    // Réponse au toucher : le bouton s'enfonce, rebondit, une onde part du doigt, la flèche « tombe » et un anneau s'élargit.
    function burst(btn, ev) {
      var rect = btn.getBoundingClientRect();
      var diameter = Math.max(rect.width, rect.height) * 2;
      var cx = rect.width / 2;
      var cy = rect.height / 2;
      if (ev && typeof ev.clientX === 'number' && ev.clientX > 0) {
        cx = ev.clientX - rect.left;
        cy = ev.clientY - rect.top;
      }
      var wave = document.createElement('div');
      wave.style.cssText = 'all:initial;position:absolute;pointer-events:none;border-radius:50%;background:rgba(255,255,255,.55);' +
        'width:' + diameter + 'px;height:' + diameter + 'px;left:' + (cx - diameter / 2) + 'px;top:' + (cy - diameter / 2) + 'px;';
      btn.appendChild(wave);
      var waveAnim = animate(wave, [{ transform: 'scale(0)', opacity: 0.65 }, { transform: 'scale(1)', opacity: 0 }], { duration: 520, easing: 'ease-out' });
      window.setTimeout(function () { try { btn.removeChild(wave); } catch (e) { } }, waveAnim ? 580 : 0);
      var arrow = btn.firstChild;
      if (arrow) {
        animate(arrow, [
          { transform: 'translateY(0)', opacity: 1 },
          { transform: 'translateY(8px)', opacity: 0, offset: 0.4 },
          { transform: 'translateY(-8px)', opacity: 0, offset: 0.41 },
          { transform: 'translateY(0)', opacity: 1 }
        ], { duration: 560, easing: 'cubic-bezier(.3,.7,.3,1)' });
      }
      animate(btn, [
        { boxShadow: SHADOW + ',0 0 0 0 rgba(183,28,28,.65)' },
        { boxShadow: SHADOW + ',0 0 0 20px rgba(183,28,28,0)' }
      ], { duration: 560, easing: 'ease-out' });
    }

    var lastTap = 0;
    function tap(rec, btn, ev) {
      var now = Date.now();
      if (now - lastTap < 700) { return; }
      lastTap = now;
      burst(btn, ev);
      var payload;
      try { payload = describe(rec.el); } catch (e) { return; }
      // Court délai : on voit l'animation du bouton avant que la feuille de choix n'apparaisse.
      window.setTimeout(function () { send(payload); }, 240);
    }

    function wire(btn, rec) {
      var press = null;
      function down() {
        if (press) { try { press.cancel(); } catch (e) { } }
        press = animate(btn, [{ transform: 'scale(1)' }, { transform: 'scale(0.88)' }], { duration: 110, easing: 'cubic-bezier(.2,.8,.2,1)', fill: 'forwards' });
      }
      function up() {
        if (press) { try { press.cancel(); } catch (e) { } press = null; }
        animate(btn, [{ transform: 'scale(0.88)' }, { transform: 'scale(1.07)', offset: 0.55 }, { transform: 'scale(1)' }], { duration: 260, easing: 'ease-out' });
      }
      var downEvents = window.PointerEvent ? ['pointerdown'] : ['touchstart', 'mousedown'];
      var upEvents = window.PointerEvent ? ['pointerup', 'pointercancel'] : ['touchend', 'touchcancel', 'mouseup'];
      downEvents.forEach(function (name) { btn.addEventListener(name, function (ev) { ev.stopPropagation(); down(); }, false); });
      upEvents.forEach(function (name) { btn.addEventListener(name, function (ev) { ev.stopPropagation(); up(); }, false); });
      ['touchstart', 'touchend', 'mousedown', 'mouseup', 'pointerdown', 'pointerup', 'contextmenu'].forEach(function (name) {
        btn.addEventListener(name, function (ev) { ev.stopPropagation(); }, false);
      });
      btn.addEventListener('click', function (ev) {
        ev.preventDefault();
        ev.stopPropagation();
        if (!ev.isTrusted) { return; }
        tap(rec, btn, ev);
      }, false);
    }

    function makeButton(rec) {
      var btn = document.createElement('div');
      btn.setAttribute('role', 'button');
      btn.setAttribute('aria-label', LABEL);
      btn.style.cssText = BTN_CSS;
      btn.appendChild(makeIcon());
      wire(btn, rec);
      layer.appendChild(btn);
      animate(btn, [{ opacity: 0, transform: 'scale(0.6)' }, { opacity: 1, transform: 'scale(1)' }], { duration: 200, easing: 'cubic-bezier(.2,.8,.2,1.2)' });
      return btn;
    }
    function place(rec, x, y, diameter) {
      if (!rec.btn) { rec.btn = makeButton(rec); }
      var st = rec.btn.style;
      st.left = x.toFixed(1) + 'px';
      st.top = y.toFixed(1) + 'px';
      st.width = diameter.toFixed(1) + 'px';
      st.height = diameter.toFixed(1) + 'px';
    }

    // ----- Placement : en bas à droite de la partie visible de chaque élément -----
    var layoutTimer = 0;
    function layoutSoon() {
      if (layoutTimer) { return; }
      layoutTimer = window.setTimeout(function () {
        layoutTimer = 0;
        try { layout(); } catch (e) { }
      }, 60);
    }
    function layout() {
      var vp = viewport();
      var d = SIZE / vp.s;
      var m = MARGIN / vp.s;
      var need = (SIZE + MARGIN) / vp.s;
      var count = 0;
      var files = 0;     // pour le bouton flottant de l'application : fichiers « sûrs » de la page + fichiers vus à l'écran sans bouton
      for (var i = 0; i < records.length; i++) {
        var rec = records[i];
        var el = rec.el;
        var placed = false;
        if (connected(el)) {
          var rect = el.getBoundingClientRect();
          if (sizeOk(el, rect)) {
            if (rec.strong) { files++; }
            var onScreen = rect.bottom > vp.t && rect.top < vp.b && rect.right > vp.l && rect.left < vp.r;
            if (onScreen && count < MAX_BUTTONS && displayed(el)) {
              var left = Math.max(rect.left, vp.l);
              var top = Math.max(rect.top, vp.t);
              var right = Math.min(rect.right, vp.r);
              var bottom = Math.min(rect.bottom, vp.b);
              var x = 0;
              var y = 0;
              if (el.tagName === 'A' && rect.height * vp.s < SIZE * 1.5) {
                // Lien en ligne de texte : le bouton se pose à droite de la ligne, centré dans sa hauteur.
                x = Math.min(rect.right + 6 / vp.s, vp.r - d - m);
                y = Math.min(Math.max(rect.top + rect.height / 2 - d / 2, vp.t + m), vp.b - d - m);
                placed = x >= vp.l && y >= vp.t;
              } else if (right - left >= need && bottom - top >= need) {
                x = right - d - m;
                y = bottom - d - m;
                placed = true;
              }
              if (placed) {
                count++;
                place(rec, x, y, d);
              } else if (!rec.strong) {
                files++;     // à l'écran mais sans place pour un bouton : le bouton flottant prend le relais
              }
            }
          }
        }
        if (!placed) { dropButton(rec); }
      }
      report(files, count);
    }

    // Le fichier principal de la page (vidéo avant son, son avant lien, lien avant image ; ce qui est à l'écran d'abord) :
    // appelé par le bouton flottant de l'application quand aucun bouton de la page n'est visible.
    function pick() {
      var vp = viewport();
      var best = null;
      var bestScore = -1;
      for (var i = 0; i < records.length; i++) {
        var el = records[i].el;
        if (!connected(el)) { continue; }
        var rect = el.getBoundingClientRect();
        if (!sizeOk(el, rect)) { continue; }
        var onScreen = rect.bottom > vp.t && rect.top < vp.b && rect.right > vp.l && rect.left < vp.r;
        var tag = el.tagName;
        var weight = tag === 'VIDEO' ? 4 : (tag === 'AUDIO' ? 3 : (tag === 'IMG' ? 1 : 2));
        var score = (onScreen ? 1e9 : 0) + weight * 1e7 + Math.min(rect.width * rect.height, 9e6);
        if (score > bestScore) { best = el; bestScore = score; }
      }
      if (!best) { return false; }
      var payload;
      try { payload = describe(best); } catch (e) { return false; }
      send(payload);
      return true;
    }
    try {
      Object.defineProperty(window, '__novaPick', { value: pick, configurable: true });
    } catch (defineError) {
      window.__novaPick = pick;
    }

    // ----- Mise à jour quand la page change -----
    var scanTimer = 0;
    function scanSoon() {
      if (scanTimer) { return; }
      scanTimer = window.setTimeout(function () {
        scanTimer = 0;
        try { if (mount()) { scan(); layout(); } } catch (e) { }
      }, 350);
    }
    try {
      if (window.MutationObserver) { new MutationObserver(scanSoon).observe(document, { childList: true, subtree: true }); }
    } catch (observerError) { }
    window.addEventListener('scroll', layoutSoon, true);
    window.addEventListener('resize', layoutSoon, false);
    window.addEventListener('orientationchange', layoutSoon, false);
    window.addEventListener('load', scanSoon, false);
    document.addEventListener('DOMContentLoaded', scanSoon, false);
    try {
      if (window.visualViewport) {
        window.visualViewport.addEventListener('resize', layoutSoon);
        window.visualViewport.addEventListener('scroll', layoutSoon);
      }
    } catch (viewportError) { }

    // Boucle de sécurité : tourne même si la page ne déclenche aucun événement (et se replace si la page a retiré nos boutons).
    var ticks = 0;
    function tick() {
      try {
        if (mount()) {
          if (ticks % 4 === 0) { scan(); }
          layout();
        }
      } catch (e) { }
      ticks++;
      window.setTimeout(tick, records.length ? 700 : 1600);
    }
    tick();
  }
})();
"""
