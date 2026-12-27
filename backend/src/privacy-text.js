// FICHIER GÉNÉRÉ — ne pas modifier à la main.
// Source : app/src/main/res/values/strings.xml (clés privacy_*).
// Pour le régénérer : python3 tools/sync_privacy_page.py
export const POLICY = {
  "title": "Politique de confidentialité",
  "intro": "NovaStream te permet de découvrir et de regarder des vidéos YouTube, de naviguer sur le Web et d’y télécharger des fichiers (jamais depuis YouTube), de regarder les vidéos de ton téléphone et d’enregistrer les statuts WhatsApp que tu as déjà regardés. Voici, simplement, quelles données sont utilisées et pourquoi.",
  "sections": [
    {
      "title": "Services YouTube",
      "body": "NovaStream utilise les services d’API YouTube. En utilisant NovaStream, tu acceptes d’être lié par les Conditions d’utilisation de YouTube. Les règles de confidentialité de Google s’appliquent aux données reçues de YouTube.",
      "links": [
        {
          "label": "Conditions d’utilisation de YouTube",
          "url": "https://www.youtube.com/t/terms"
        },
        {
          "label": "Règles de confidentialité de Google",
          "url": "https://policies.google.com/privacy"
        }
      ]
    },
    {
      "title": "Ce qui est envoyé à notre serveur",
      "body": "Quand tu ouvres l’accueil ou lances une recherche, l’app envoie à notre serveur la catégorie choisie, le texte recherché et la région des vidéos populaires. Pour « Pour vous », elle peut demander les vidéos populaires de quelques catégories qui t’intéressent : le serveur voit ces numéros de catégorie, mais il n’a ni compte ni historique à ton sujet. Pour afficher tes vidéos enregistrées ou une liste de lecture, elle lui envoie aussi leurs identifiants. Quand tu ouvres une vidéo, elle lui demande aussi les commentaires de cette vidéo (en lecture seule) et, pour te suggérer des vidéos liées, d’autres vidéos de la même chaîne et, au besoin, les vidéos populaires de sa catégorie : le serveur reçoit alors le numéro de la vidéo, celui de la liste de sa chaîne ou celui de sa catégorie ; le classement des suggestions se fait sur ton téléphone. Les listes de vidéos se renouvellent toutes les heures. Le serveur interroge YouTube à ta place et renvoie les résultats ; il garde en mémoire quelques heures les recherches les plus demandées pour économiser le quota de YouTube. Notre serveur est hébergé chez Cloudflare : comme tout hébergeur, il voit ton adresse IP. NovaStream s’en sert uniquement pour limiter le nombre de demandes (protection contre les abus) et ne la conserve pas.",
      "links": []
    },
    {
      "title": "Lecteur YouTube et navigateur intégré",
      "body": "Les vidéos YouTube sont lues dans NovaStream par le lecteur intégré officiel de YouTube. Quand tu en lances une, YouTube reçoit les informations habituelles d’une lecture (par exemple ton adresse IP, des informations sur ton téléphone et la vidéo regardée), peut utiliser des cookies et peut afficher des publicités, comme le décrivent les règles de confidentialité de Google. Le navigateur intégré affiche les sites que tu choisis : ils reçoivent les informations habituelles d’un navigateur et peuvent enregistrer des cookies sur ton téléphone. Pour améliorer la compatibilité des connexions, NovaStream autorise aussi les cookies tiers dans ce navigateur : des domaines différents du site affiché peuvent donc déposer ou lire leurs propres cookies, notamment à des fins de session ou de suivi selon leurs règles. NovaStream ne transmet à personne les pages que tu visites et ne lit ni n’enregistre ce que tu saisis sur ces sites, mots de passe compris. La connexion à un compte Google reste interdite par Google dans certains navigateurs intégrés ; utilise le parcours de connexion officiel proposé par le service.",
      "links": []
    },
    {
      "title": "Ce que NovaStream ne collecte pas",
      "body": "NovaStream n’a ni compte ni connexion. L’app ne demande pas ton nom, ton adresse e-mail, ta position ni ton numéro de téléphone, et n’utilise ni identifiant publicitaire ni outil de mesure d’audience. Cette version de NovaStream n’affiche aucune publicité ; les vidéos YouTube peuvent toutefois contenir des publicités diffusées par YouTube.",
      "links": []
    },
    {
      "title": "Ce qui reste sur ton téléphone",
      "body": "L’app garde sur ton téléphone : les identifiants des vidéos YouTube que tu enregistres ; les vidéos de ton téléphone ajoutées à la bibliothèque (adresse du fichier, titre, favori, position de lecture) ; tes sites favoris et récents ; ton choix d’apparence et tes réglages ; tes recherches récentes, ainsi que les centres d’intérêt que l’app en déduit (catégories et chaînes des vidéos que tu ouvres, enregistres ou trouves en cherchant) pour te proposer des vidéos qui te plaisent ; l’historique des vidéos YouTube que tu ouvres (leurs numéros seulement, 100 au plus : les titres et les miniatures sont redemandés à YouTube à l’affichage) ; la liste des statuts WhatsApp que tu as enregistrés ; les informations des fichiers que tu télécharges (nom affiché, qualité, miniature et page d’origine, 500 au plus) et les copies que tu déplaces dans l’espace privé ; une copie des dernières listes de vidéos (7 jours au plus) et des miniatures et photos de chaînes déjà affichées (25 jours au plus) pour les voir sans réseau ; les icônes des sites populaires, téléchargées une seule fois ; et les cookies et données que les sites visités dans le navigateur intégré y enregistrent. Tout cela reste sur ton téléphone : le serveur ne reçoit que ce qui est décrit plus haut, au moment de chaque demande. Dans Paramètres, tu peux désactiver « Pour vous » et effacer tes centres d’intérêt et tes recherches récentes ; dans le menu Historique, tu peux retirer une vidéo, une recherche ou un site, ou tout effacer ; « Vider le cache » (onglet Moi) efface les copies temporaires, les sites récents et les données du navigateur intégré ; dans « Mes dossiers », tu peux supprimer un fichier téléchargé ou une copie de l’espace privé ; désinstaller l’app efface tout le reste, sauf les fichiers que tu as téléchargés ou enregistrés dans les dossiers publics de ton téléphone.",
      "links": []
    },
    {
      "title": "Statuts WhatsApp",
      "body": "La fonction « Statuts WhatsApp » est facultative. Si tu l’utilises, Android te demande d’autoriser NovaStream à lire un seul dossier : le dossier « .Statuses » de WhatsApp, où WhatsApp garde les statuts que tu as regardés. NovaStream n’y lit que les images et les vidéos pour te les montrer ; elle ne les envoie nulle part et ne se connecte pas à ton compte WhatsApp. Quand tu appuies sur le bouton d’enregistrement, le statut est copié dans Images/NovaStream ou Films/NovaStream sur ton téléphone. Tu peux retirer l’accès à tout moment avec « Changer de dossier ».",
      "links": []
    },
    {
      "title": "Téléchargements et espace privé",
      "body": "Dans le navigateur intégré, un bouton rond rouge apparaît près des images, vidéos, sons et documents que tu peux télécharger. Il n’apparaît jamais sur YouTube : NovaStream ne télécharge pas les vidéos de YouTube. Pour l’afficher, l’app repère les fichiers téléchargeables dans la page, sur ton téléphone seulement ; rien n’est envoyé tant que tu n’appuies pas dessus. Quand tu appuies, ton téléphone interroge directement le site qui héberge le fichier pour connaître sa taille et ses qualités, comme le ferait un navigateur : le site voit ton adresse IP et reçoit la page d’origine ainsi que, si le fichier est sur le même site, les cookies de ce site. Le fichier est ensuite téléchargé par le gestionnaire de téléchargements d’Android. Notre serveur ne reçoit ni l’adresse du fichier, ni la page d’origine, ni le fichier. Le fichier est enregistré dans le sous-dossier « NovaStream » d’un dossier public de ton téléphone (Téléchargements, Films, Musique, Images ou Documents) : il y reste si tu désinstalles l’app et les applications autorisées à lire ces dossiers peuvent le voir. Pour l’écran « Mes dossiers », l’app garde seulement sur ton téléphone le nom affiché, la qualité, l’adresse de la miniature et celle de la page d’origine de tes téléchargements (500 au plus). Quand tu déplaces un fichier dans l’espace privé, l’app en garde une copie dans son propre stockage, que seule NovaStream peut lire et qui ne s’ouvre qu’avec le verrouillage de ton écran ; cette copie n’est pas chiffrée et disparaît si tu désinstalles l’app ou effaces ses données. Ne télécharge que ce que tu as le droit de copier.",
      "links": []
    },
    {
      "title": "Services tiers",
      "body": "Les miniatures des vidéos et les photos des chaînes sont chargées depuis les serveurs d’images de YouTube. Les icônes des sites sont téléchargées une seule fois, au premier lancement, depuis un service de Google, qui reçoit le nom de domaine du site. Les vidéos YouTube sont lues par le lecteur de YouTube et les sites que tu ouvres s’affichent dans le navigateur intégré : leurs propres règles de confidentialité s’appliquent alors. Quand tu lis un lien direct ou télécharges un fichier, l’app se connecte au site qui l’héberge. NovaStream ne vend pas tes données et ne les partage avec aucun annonceur.",
      "links": []
    },
    {
      "title": "Retirer un accès Google",
      "body": "D’anciennes versions de NovaStream permettaient de se connecter avec un compte Google. Si tu l’as fait, tu peux retirer l’accès de NovaStream à tout moment dans les paramètres de sécurité de ton compte Google.",
      "links": [
        {
          "label": "Gérer les accès de mon compte Google",
          "url": "https://myaccount.google.com/permissions"
        }
      ]
    },
    {
      "title": "Âge minimum",
      "body": "NovaStream est réservée aux personnes d’au moins 13 ans, comme YouTube.",
      "links": []
    },
    {
      "title": "Modifications",
      "body": "Si cette politique change, l’app te demandera de l’accepter à nouveau.",
      "links": []
    }
  ],
  "contactTitle": "Contact",
  "contactBody": "Pour toute question ou demande de suppression de données : {email}"
};
