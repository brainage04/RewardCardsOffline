#!/usr/bin/env bash
# Installs the built Linux desktop app for the current user so it shows in the KDE launcher with its icon.
#
#   scripts/install-desktop.sh [APP_DIR]     APP_DIR defaults to the :desktopApp:createDistributable output
#   scripts/install-desktop.sh --uninstall
#
# Everything lands under $XDG_DATA_HOME (default ~/.local/share): the app in rewardcards/app, a launcher in ~/.local/bin/rewardcards,
# rewardcards.desktop and the icon desktopApp/packaging/rewardcards.svg.
# Needs rsync. On NixOS the app also needs libGL, libX11, libfontconfig and libstdc++, which Skiko loads at start. The launcher puts
# them first on LD_LIBRARY_PATH from the pinned nixpkgs of /etc/nixos, plus /run/opengl-driver/lib for the GPU driver.
# Every /nix/store path the app or the launcher uses gets a GC root under rewardcards/gcroots, so nix-collect-garbage keeps them.
set -euo pipefail

name=RewardCardsOffline
title='Reward Cards Offline'
id=rewardcards
categories='Utility;'
comment='Loyalty card barcodes, stored on this computer'
# AWT names the window after the main class, with dots as dashes:
# https://github.com/openjdk/jdk/blob/jdk-25-ga/src/java.desktop/unix/classes/sun/awt/X11/XToolkit.java#L393-L403
wm_class=com-local-rewardcards-MainKt
# Attributes of the pinned nixpkgs whose lib folders the launcher needs.
lib_attrs=(libglvnd libx11 fontconfig.lib stdenv.cc.cc.lib)

repo=$(cd "$(dirname "$0")/.." && pwd)
data=${XDG_DATA_HOME:-$HOME/.local/share}
dest=$data/$id
launcher=$HOME/.local/bin/$id
entry=$data/applications/$id.desktop
icon=$data/icons/hicolor/scalable/apps/$id.svg

if [[ ${1:-} == --uninstall ]]; then
  # The cards are in the same folder and stay.
  rm -rf -- "$dest/app" "$dest/gcroots" "$launcher" "$entry" "$icon"
  echo "Removed $name. Its cards stay in $dest"
  exit 0
fi

app=${1:-$repo/desktopApp/build/compose/binaries/main/app/$name}
[[ -x $app/bin/$name ]] || { echo "install-desktop: $app/bin/$name is not built. Run :desktopApp:createDistributable first." >&2; exit 1; }

mkdir -p "$dest" "$(dirname "$launcher")" "$(dirname "$entry")" "$(dirname "$icon")"
library_line=
if [[ -e /etc/NIXOS ]]; then
  # GC roots: one per library attribute, and one per store path found inside the app (the jlink runtime's rpaths).
  # The new roots join the old ones, which go only after the new app is in place.
  roots=$dest/gcroots/$(date +%s%N)
  mkdir -p "$roots/libs" "$roots/refs"
  lib_path=
  for attr in "${lib_attrs[@]}"; do
    attr_path=$(nix eval --raw --inputs-from /etc/nixos "nixpkgs#$attr.outPath")
    nix-store --add-root "$roots/libs/$attr" --indirect --realise "$attr_path" >/dev/null
    lib_path+=$attr_path/lib:
  done
  while read -r store_path; do
    [[ -e $store_path ]] || { echo "install-desktop: the app needs $store_path, which this host does not have" >&2; exit 1; }
    nix-store --add-root "$roots/refs/$(basename "$store_path")" --indirect --realise "$store_path" >/dev/null
  done < <(grep -rhaoE '/nix/store/[0-9a-z]{32}-[A-Za-z0-9+._-]+' "$app" | sort -u)
  library_line="export LD_LIBRARY_PATH=\"${lib_path}/run/opengl-driver/lib\${LD_LIBRARY_PATH:+:\$LD_LIBRARY_PATH}\""
fi
rsync -a --delete "$app/" "$dest/app/"

cat >"$launcher" <<EOF
#!/usr/bin/env bash
$library_line
exec "$dest/app/bin/$name" "\$@"
EOF
chmod +x "$launcher"
[[ -z $library_line ]] || find "$dest/gcroots" -mindepth 1 -maxdepth 1 ! -path "$roots" -exec rm -r -- {} +

cp "$repo/desktopApp/packaging/$id.svg" "$icon"
cat >"$entry" <<EOF
[Desktop Entry]
Type=Application
Name=$title
Comment=$comment
Exec=$launcher
Icon=$id
Terminal=false
Categories=$categories
StartupWMClass=$wm_class
EOF
echo "Installed $name: $entry"
