#!/usr/bin/env bash
# IVLO TV : installation et nettoyage d'une TV Android depuis un ordinateur du même réseau (ADB réseau, port 5555).
# macOS / Linux : bash ivlo.sh ...      Windows : dans « Git Bash » (fourni avec Git pour Windows).
# Prérequis : adb (Android platform-tools) dans le PATH.
#
#   bash ivlo.sh check   IP          connexion + infos TV (à lancer en premier)
#   bash ivlo.sh backup              sauvegarde : paquets, paquets désactivés, propriétés, réglages
#   bash ivlo.sh install chemin.apk  installe IVLO TV, donne ses accès, en fait l'écran d'accueil et la veille
#   bash ivlo.sh clean   [sur|choix] désactive les apps superflues par lots de 5 (jamais de désinstallation)
#   bash ivlo.sh perf                animations système à 0,5x
#   bash ivlo.sh dns                 DNS privé anti-pubs (après confirmation)
#   bash ivlo.sh restore             réactive tout ce que ce script a désactivé
#   bash ivlo.sh close               ferme l'ADB réseau et vérifie que le port 5555 est fermé
set -u
HERE="$(cd "$(dirname "$0")" && pwd)"
LIST="$HERE/../android/app/src/main/res/raw/clean_list.txt"
STATE="$HERE/.ivlo-tv"          # cible courante et journal de restauration
mkdir -p "$STATE"
PKG=com.ivlo.tv

say() { printf '\n\033[1m%s\033[0m\n' "$*"; }
die() { printf '\nErreur : %s\n' "$*" >&2; exit 1; }
target() { [ -f "$STATE/target" ] && cat "$STATE/target" || die "lancez d'abord : bash ivlo.sh check IP"; }
sh1() { adb -s "$(target)" shell "$@" 2>&1 | tr -d '\r'; }   # une commande par appel, jamais de chaîne de commandes pm

command -v adb >/dev/null || die "adb introuvable. Installez Android platform-tools et ajoutez-le au PATH."

# --- règles de protection (identiques à l'écran Nettoyage de l'app) ---
protected() {
  local p; p="$(printf '%s' "$1" | tr 'A-Z' 'a-z')"
  case "$p" in
    android|com.android.systemui|com.android.shell|com.android.phone|com.android.settings|com.android.tv.settings|\
    com.android.vending|com.google.android.gms|com.google.android.gsf|\
    com.android.permissioncontroller|com.google.android.permissioncontroller|\
    com.android.packageinstaller|com.google.android.packageinstaller|\
    com.android.ext.services|com.google.android.ext.services|com.android.ext.shared|com.google.android.ext.shared|\
    com.android.modulemetadata|com.google.android.modulemetadata|com.android.documentsui|com.google.android.documentsui|\
    com.android.statementservice|com.google.android.tungsten.setupwraith|com.google.android.apps.tv.launcherx.coreservices|$PKG) return 0 ;;
    com.google.android.overlay.modules*|com.android.inputmethod*|com.hisilicon*|com.hisi*) return 0 ;;
    com.android.providers.calendar|com.android.providers.contacts|com.android.providers.userdictionary|com.android.providers.blockednumber) ;;
    com.android.providers.*) return 0 ;;
  esac
  for w in tvinput hdmi tuner remote bluetooth keyboard .ime inputmethod middleware factory .fac tvserver tvservice cec dtv atv livetv tv.settings setupwizard setupwraith; do
    case "$p" in *"$w"*) return 0 ;; esac
  done
  return 1
}

cmd_check() {
  local ip="${1:-}"; [ -n "$ip" ] || die "usage : bash ivlo.sh check 192.168.1.x"
  case "$ip" in *:*) ;; *) ip="$ip:5555" ;; esac
  say "Connexion à $ip"
  adb connect "$ip" | tr -d '\r'
  sleep 2
  adb -s "$ip" get-state >/dev/null 2>&1 || die "pas de réponse ADB sur $ip. Si la TV affiche « Autoriser le débogage ? », acceptez puis relancez. Sinon l'ADB réseau est fermé : voir README (installation par clé USB)."
  echo "$ip" > "$STATE/target"
  say "TV"
  echo "Modèle   : $(sh1 getprop ro.product.model)"
  echo "Android  : $(sh1 getprop ro.build.version.release) (API $(sh1 getprop ro.build.version.sdk))"
  echo "Build    : $(sh1 getprop ro.build.display.id)"
  echo "Lanceur  : $(sh1 cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME | tail -1)"
  echo "Mémoire  : $(sh1 cat /proc/meminfo | head -2 | tr -s ' ' | paste -sd' ' -)"
}

cmd_backup() {
  local d="$HERE/sauvegarde-$(date +%Y%m%d-%H%M%S)"; mkdir -p "$d"
  say "Sauvegarde dans $d"
  sh1 pm list packages -f > "$d/paquets.txt"
  sh1 pm list packages -d > "$d/paquets-desactives.txt"
  sh1 pm list packages -3 > "$d/paquets-installes.txt"
  sh1 getprop > "$d/getprop.txt"
  for ns in global secure system; do sh1 settings list "$ns" > "$d/settings-$ns.txt"; done
  echo "$d" > "$STATE/last_backup"
  wc -l "$d"/*.txt | tail -1
}

cmd_install() {
  local apk="${1:-}"; [ -f "$apk" ] || die "usage : bash ivlo.sh install ivlo-tv.apk"
  [ -f "$STATE/last_backup" ] || cmd_backup
  say "Copie de l'APK"
  adb -s "$(target)" push "$apk" /data/local/tmp/ivlo-tv.apk | tr -d '\r' | tail -1
  say "Installation (pm install, plus fiable que adb install sur Android 14)"
  local r; r="$(sh1 pm install -r /data/local/tmp/ivlo-tv.apk)"; echo "$r"
  case "$r" in *UPDATE_INCOMPATIBLE*|*INCONSISTENT_CERTIFICATES*)
    # nouvelle signature (APK compilé ailleurs) : on remplace l'ancienne version (fond choisi et historique repartent de zéro)
    echo "Signature différente : remplacement de l'ancienne version."
    sh1 pm uninstall $PKG
    sh1 pm install /data/local/tmp/ivlo-tv.apk ;;
  esac
  sh1 rm -f /data/local/tmp/ivlo-tv.apk >/dev/null
  say "Accès de l'app"
  sh1 appops set $PKG GET_USAGE_STATS allow          # « Reprendre » : apps récentes
  sh1 pm grant $PKG android.permission.READ_MEDIA_IMAGES 2>/dev/null   # fonds depuis la TV ou une clé USB
  sh1 pm grant $PKG com.android.providers.tv.permission.READ_EPG_DATA 2>/dev/null
  say "Écran d'accueil et veille"
  sh1 cmd package set-home-activity $PKG/.HomeActivity
  sh1 settings put secure screensaver_components $PKG/.VeilleDream
  sh1 settings put secure screensaver_enabled 1
  sh1 input keyevent KEYCODE_HOME
  sleep 2
  sh1 dumpsys activity activities | grep -m1 mFocusedApp
  sh1 dumpsys activity activities | grep -q "$PKG/.HomeActivity" && echo "OK : IVLO TV est l'accueil." || echo "À vérifier : appuyez sur HOME et choisissez IVLO TV si la TV le demande."
}

cmd_perf() {
  say "Animations à 0,5x (réversible : remettre 1)"
  for k in window_animation_scale transition_animation_scale animator_duration_scale; do sh1 settings put global $k 0.5; done
}

# désactive une liste de paquets, par lots de 5 avec une capture d'écran entre deux lots
disable_batch() {
  local log="$STATE/restore.txt" n=0 lot=1
  for p in "$@"; do
    if protected "$p"; then echo "  protégé, ignoré : $p"; continue; fi
    local r; r="$(sh1 pm disable-user --user 0 "$p")"
    echo "  $p : $r"
    case "$r" in *disabled*|*"new state"*) echo "$p" >> "$log" ;; esac
    n=$((n+1))
    if [ $((n % 5)) -eq 0 ]; then
      adb -s "$(target)" exec-out screencap -p > "$STATE/lot-$lot.png" 2>/dev/null
      echo "  capture : $STATE/lot-$lot.png  (vérifiez que l'écran est normal)"
      lot=$((lot+1))
      read -r -p "  Continuer ? [O/n] " a; case "$a" in n|N) return ;; esac
    fi
  done
}

cmd_clean() {
  local mode="${1:-sur}"
  [ -f "$LIST" ] || die "liste introuvable : $LIST"
  [ -f "$STATE/last_backup" ] || cmd_backup
  local enabled; enabled="$(sh1 pm list packages -e | sed 's/^package://')"
  local todo=()
  while IFS='|' read -r p cat why; do
    case "$p" in ''|\#*) continue ;; esac
    printf '%s\n' "$enabled" | grep -qx "$p" || continue
    if [ "$cat" = "sur" ] && [ "$mode" = "sur" ]; then todo+=("$p")
    elif [ "$cat" = "choix" ] && [ "$mode" = "choix" ]; then
      read -r -p "Désactiver $p ($why) ? [o/N] " a </dev/tty
      case "$a" in o|O|y|Y) todo+=("$p") ;; esac
    fi
  done < "$LIST"
  [ ${#todo[@]} -gt 0 ] || { say "Rien à désactiver ($mode)."; return; }
  say "Désactivation ($mode) : ${#todo[@]} paquet(s)"
  disable_batch "${todo[@]}"
  say "Journal de restauration : $STATE/restore.txt"
  echo "Redémarrage conseillé : bash ivlo.sh reboot"
}

cmd_reboot() {
  say "Écriture des données puis redémarrage dans 15 s"
  sh1 sync; sleep 15; adb -s "$(target)" reboot
}

cmd_restore() {
  local log="$STATE/restore.txt"
  [ -f "$log" ] || die "rien à restaurer"
  say "Réactivation"
  sort -u "$log" | while read -r p; do [ -n "$p" ] && echo "  $p : $(sh1 pm enable "$p")"; done
  mv "$log" "$log.$(date +%s).fait"
}

cmd_dns() {
  say "DNS privé anti-pubs (dns.adguard-dns.com)"
  echo "Si votre box filtre déjà la publicité (ou utilise un DNS imposé par votre opérateur pour la TV), ne le faites pas."
  read -r -p "Activer sur cette TV ? [o/N] " a
  case "$a" in o|O|y|Y)
    sh1 settings put global private_dns_mode hostname
    sh1 settings put global private_dns_specifier dns.adguard-dns.com
    echo "Activé. Pour annuler : bash ivlo.sh dns-off" ;;
  esac
}

cmd_dns_off() { sh1 settings put global private_dns_mode opportunistic; echo "DNS privé : automatique."; }

cmd_close() {
  say "Fermeture de l'ADB réseau"
  echo "Attention : si votre TV n'a pas d'« Options pour les développeurs », la rouvrir peut demander une réinitialisation."
  read -r -p "Fermer quand même ? [o/N] " a
  case "$a" in o|O|y|Y) ;; *) return ;; esac
  local t; t="$(target)"
  sh1 settings put global adb_enabled 0 >/dev/null
  sleep 3
  adb disconnect "$t" >/dev/null 2>&1
  local host="${t%:*}"
  if (exec 3<>"/dev/tcp/$host/5555") 2>/dev/null; then echo "Le port 5555 répond encore : fermez « Débogage » dans les réglages de la TV."; else echo "OK : port 5555 fermé."; fi
}

case "${1:-}" in
  check) shift; cmd_check "$@" ;;
  backup) cmd_backup ;;
  install) shift; cmd_install "$@" ;;
  clean) shift; cmd_clean "$@" ;;
  perf) cmd_perf ;;
  dns) cmd_dns ;;
  dns-off) cmd_dns_off ;;
  restore) cmd_restore ;;
  reboot) cmd_reboot ;;
  close) cmd_close ;;
  *) sed -n '2,16p' "$0" ;;
esac
