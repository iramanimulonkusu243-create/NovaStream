package com.example.novastream.ui.browser

import org.json.JSONObject

/** Nom sous lequel la page voit le pont vers l'application (`window.NovaDownload.request(...)`). */
const val DOWNLOAD_BRIDGE_NAME = "NovaDownload"

/**
 * Le script du bouton de téléchargement, avec le texte de l'info-bulle dans la langue de l'application.
 * Il n'est jamais lancé sur YouTube (l'application ne l'injecte pas, et le script se retire de lui-même).
 */
fun downloadButtonsScript(label: String): String =
    DOWNLOAD_BUTTONS_SCRIPT.replace("__NOVA_LABEL__", JSONObject.quote(label.take(40)))

/**
 * Script lancé une fois par page du navigateur intégré (hors YouTube). Il pose un bouton rond et rouge en bas à droite
 * de chaque image, vidéo, son et lien vers un fichier visibles à l'écran. Un appui envoie à l'application la liste
 * des versions du fichier que la page expose (adresses, libellés de qualité, affiche) ; l'application demande alors
 * la confirmation de la personne avant tout téléchargement.
 *
 * Ce que le script ne fait pas : il ne lit pas ce qui est saisi dans la page, il n'envoie rien sur le réseau, il ne
 * modifie pas les éléments de la page et il ne télécharge rien tout seul. Les boutons vivent dans un conteneur isolé
 * (shadow DOM fermé) posé à côté de la page, avec une feuille de style qui n'est pas bloquée par les règles de
 * sécurité des sites (CSP).
 */
private const val DOWNLOAD_BUTTONS_SCRIPT: String = """
(function () {
  'use strict';
  if (window.__novaDownloads || window.top !== window) { return; }
  var host = String(location.hostname || '').toLowerCase();
  if (/(^|\.)(youtube\.com|youtu\.be|youtube-nocookie\.com|googlevideo\.com|ytimg\.com|ggpht\.com)$/.test(host)) { return; }
  if (!window.NovaDownload || typeof window.NovaDownload.request !== 'function') { return; }
  window.__novaDownloads = true;

  var LABEL = __NOVA_LABEL__;
  var SIZE = 44;
  var MARGIN = 8;
  var MAX_BUTTONS = 40;
  var MAX_ITEMS = 12;
  var EXT = /\.(mp4|m4v|mkv|webm|avi|mov|wmv|flv|3gp|3g2|mpg|mpeg|ogv|mp3|m4a|aac|wav|flac|ogg|oga|opus|wma|amr|mka|jpg|jpeg|png|gif|webp|bmp|svg|avif|heic|heif|pdf|docx?|xlsx?|pptx?|odt|ods|odp|txt|rtf|csv|epub|mobi|zip|rar|7z|tar|gz|tgz|bz2|xz|iso|apk|xapk|apks)$/i;
  var IMAGE_EXT = /\.(jpe?g|png|gif|webp|bmp|avif|heic|heif)$/i;

  var CSS =
    '.layer{position:fixed;top:0;left:0;width:100vw;height:100vh;pointer-events:none;overflow:hidden}' +
    '.btn{position:absolute;width:' + SIZE + 'px;height:' + SIZE + 'px;border:0;margin:0;padding:0;border-radius:50%;' +
    'background:#E5322D;box-shadow:0 2px 10px rgba(0,0,0,.4);pointer-events:auto;cursor:pointer;display:flex;' +
    'align-items:center;justify-content:center;opacity:.96;transform:scale(1);-webkit-tap-highlight-color:transparent;' +
    'touch-action:manipulation;transition:transform .16s cubic-bezier(.2,.8,.2,1.25),opacity .2s ease}' +
    '.btn:active{transform:scale(.86)}' +
    '.btn svg{width:22px;height:22px;fill:none;stroke:#fff;stroke-width:2.4;stroke-linecap:round;stroke-linejoin:round}' +
    '.btn.go{animation:ripple .55s ease-out}' +
    '.btn.go svg{animation:drop .5s cubic-bezier(.3,.7,.3,1)}' +
    '@keyframes ripple{0%{box-shadow:0 0 0 0 rgba(229,50,45,.65),0 2px 10px rgba(0,0,0,.4)}' +
    '100%{box-shadow:0 0 0 20px rgba(229,50,45,0),0 2px 10px rgba(0,0,0,.4)}}' +
    '@keyframes drop{0%{transform:translateY(-5px)}45%{transform:translateY(5px)}100%{transform:translateY(0)}}';

  var hostEl = document.createElement('div');
  hostEl.style.cssText = 'all:initial;position:fixed;top:0;left:0;width:0;height:0;z-index:2147483647;';
  var root = hostEl.attachShadow({ mode: 'closed' });
  try {
    var sheet = new CSSStyleSheet();
    sheet.replaceSync(CSS);
    root.adoptedStyleSheets = [sheet];
  } catch (e) {
    var styleEl = document.createElement('style');
    styleEl.textContent = CSS;
    root.appendChild(styleEl);
  }
  var layer = document.createElement('div');
  layer.className = 'layer';
  root.appendChild(layer);
  (document.documentElement || document.body).appendChild(hostEl);

  var SVG_NS = 'http://www.w3.org/2000/svg';
  function icon() {
    var svg = document.createElementNS(SVG_NS, 'svg');
    svg.setAttribute('viewBox', '0 0 24 24');
    ['M12 4v11', 'M7 11l5 5 5-5', 'M5 20h14'].forEach(function (d) {
      var path = document.createElementNS(SVG_NS, 'path');
      path.setAttribute('d', d);
      svg.appendChild(path);
    });
    return svg;
  }

  function abs(url) {
    try { return new URL(String(url), document.baseURI).href; } catch (e) { return ''; }
  }
  function pathOf(url) { return String(url || '').split('#')[0].split('?')[0]; }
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

  // ----- Quels éléments reçoivent un bouton -----
  function isCandidate(el) {
    var tag = el.tagName;
    if (tag === 'VIDEO' || tag === 'AUDIO' || tag === 'IMG') { return true; }
    if (tag === 'A') {
      if (el.querySelector('img,video')) { return false; }
      if (el.hasAttribute('download')) { return true; }
      var href = el.getAttribute('href') || '';
      return EXT.test(pathOf(href));
    }
    return false;
  }

  function qualifies(el, rect) {
    if (rect.width < 1 || rect.height < 1) { return false; }
    var tag = el.tagName;
    var style = window.getComputedStyle(el);
    if (style.visibility === 'hidden' || style.display === 'none') { return false; }
    if (tag === 'IMG') {
      var src = el.currentSrc || el.src || '';
      return rect.width >= 120 && rect.height >= 90 && src.indexOf('data:') !== 0;
    }
    if (tag === 'VIDEO' || tag === 'AUDIO') { return rect.width >= 120 && rect.height >= 40; }
    return true;
  }

  // ----- Boutons -----
  var seen = new WeakSet();
  var visible = new Set();
  var buttons = new Map();
  var scheduled = false;
  var lastTap = 0;

  function removeButton(el) {
    var button = buttons.get(el);
    if (button) {
      layer.removeChild(button);
      buttons.delete(el);
    }
  }

  function ensureButton(el) {
    var button = buttons.get(el);
    if (button) { return button; }
    button = document.createElement('button');
    button.type = 'button';
    button.className = 'btn';
    button.setAttribute('aria-label', LABEL);
    button.title = LABEL;
    button.appendChild(icon());
    ['pointerdown', 'touchstart', 'mousedown'].forEach(function (name) {
      button.addEventListener(name, function (ev) { ev.stopPropagation(); }, true);
    });
    button.addEventListener('click', function (ev) {
      ev.preventDefault();
      ev.stopPropagation();
      onTap(el, button, ev);
    }, true);
    layer.appendChild(button);
    buttons.set(el, button);
    return button;
  }

  function schedule() {
    if (!scheduled) {
      scheduled = true;
      window.requestAnimationFrame(layoutButtons);
    }
  }

  function layoutButtons() {
    scheduled = false;
    var vw = window.innerWidth;
    var vh = window.innerHeight;
    var count = 0;
    visible.forEach(function (el) {
      if (!el.isConnected) {
        visible.delete(el);
        removeButton(el);
        return;
      }
      var rect = el.getBoundingClientRect();
      if (count >= MAX_BUTTONS || !qualifies(el, rect)) {
        removeButton(el);
        return;
      }
      var left = Math.max(rect.left, 0);
      var top = Math.max(rect.top, 0);
      var right = Math.min(rect.right, vw);
      var bottom = Math.min(rect.bottom, vh);
      var x;
      var y;
      if (el.tagName === 'A' && rect.height < SIZE * 1.5) {
        // Lien en ligne de texte : le bouton se pose à droite de la ligne, centré dans sa hauteur.
        x = Math.min(rect.right + 6, vw - SIZE - MARGIN);
        y = rect.top + rect.height / 2 - SIZE / 2;
        if (rect.bottom < 0 || rect.top > vh) { removeButton(el); return; }
      } else {
        if (right - left < SIZE + MARGIN || bottom - top < SIZE + MARGIN) { removeButton(el); return; }
        x = right - SIZE - MARGIN;
        y = bottom - SIZE - MARGIN;
      }
      count++;
      var button = ensureButton(el);
      button.style.left = Math.round(x) + 'px';
      button.style.top = Math.round(y) + 'px';
    });
  }

  var observer = new IntersectionObserver(function (entries) {
    for (var i = 0; i < entries.length; i++) {
      var entry = entries[i];
      if (entry.isIntersecting) {
        visible.add(entry.target);
      } else {
        visible.delete(entry.target);
        removeButton(entry.target);
      }
    }
    schedule();
  }, { threshold: [0, 0.05] });

  function scan() {
    var nodes = document.querySelectorAll('img,video,audio,a[href],a[download]');
    for (var i = 0; i < nodes.length; i++) {
      var node = nodes[i];
      if (!seen.has(node) && isCandidate(node)) {
        seen.add(node);
        observer.observe(node);
      }
    }
    schedule();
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
      var link = el.closest('a[href]');
      if (link && (IMAGE_EXT.test(pathOf(link.getAttribute('href'))) || link.hasAttribute('download'))) {
        add(link.href, 'Original', '', 'image');
      }
      title = el.getAttribute('alt') || el.getAttribute('title') || '';
    } else {
      var named = el.getAttribute('download');
      add(el.href, '', '', 'file');
      title = (named && named !== 'download' ? named : '') || (el.textContent || '').trim().slice(0, 120) || el.getAttribute('title') || '';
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

  function onTap(el, button, ev) {
    if (!ev.isTrusted) { return; }
    var now = Date.now();
    if (now - lastTap < 600) { return; }
    lastTap = now;
    button.classList.remove('go');
    void button.offsetWidth;
    button.classList.add('go');
    window.setTimeout(function () { button.classList.remove('go'); }, 650);
    var payload;
    try { payload = describe(el); } catch (e) { return; }
    // Court délai : on voit l'animation du bouton avant que la feuille de choix n'apparaisse.
    window.setTimeout(function () {
      try { window.NovaDownload.request(JSON.stringify(payload)); } catch (e) {}
    }, 220);
  }

  // ----- Mise à jour quand la page change -----
  var scanTimer = 0;
  function scanSoon() {
    if (scanTimer) { return; }
    scanTimer = window.setTimeout(function () { scanTimer = 0; scan(); }, 500);
  }
  new MutationObserver(scanSoon).observe(document.documentElement, { childList: true, subtree: true });
  window.addEventListener('scroll', schedule, { passive: true, capture: true });
  window.addEventListener('resize', schedule, { passive: true });
  window.addEventListener('load', scan, { passive: true });
  window.setInterval(scan, 2500);
  scan();
})();
"""
