package com.example.novastream.ui.browser

/**
 * Script lancé une fois par page chargée dans l'onglet Shorts. YouTube y démarre souvent les vidéos « muettes » (règle
 * de lecture automatique des navigateurs) et attend qu'on appuie sur le haut-parleur. Ce script fait seulement ce
 * geste à la place de la personne : pour chaque vidéo de la page qui a démarré, il retire le mode muet UNE fois
 * (si elle remet ensuite le son à zéro elle-même, le script n'insiste pas). Il ne touche ni au contenu ni à la
 * lecture, et ne lit ni ne copie aucune donnée de la page.
 */
const val UNMUTE_MEDIA_SCRIPT: String = """
(function () {
  if (window.__novaStreamUnmute) { return; }
  window.__novaStreamUnmute = true;
  var handled = new WeakSet();
  function check() {
    var videos = document.getElementsByTagName('video');
    for (var i = 0; i < videos.length; i++) {
      var video = videos[i];
      if (handled.has(video)) { continue; }
      if (video.readyState === 0 && video.paused) { continue; }
      handled.add(video);
      try {
        if (video.muted) { video.muted = false; }
        if (video.volume === 0) { video.volume = 1; }
      } catch (e) {}
    }
  }
  setInterval(check, 400);
})();
"""
