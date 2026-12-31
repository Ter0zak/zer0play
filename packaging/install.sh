#!/usr/bin/env bash
# Installs ter0music for this user (no sudo):
#   the app        -> ~/.local/opt/ter0music
#   a launcher     -> ~/.local/bin/ter0music
#   the menu entry -> ~/.local/share/applications/ter0music.desktop
#   the icon       -> ~/.local/share/icons/hicolor/scalable/apps/ter0music.svg
# Run it from the unpacked release (the folder holding ter0music/ and this
# script), or from the repo after a build. Running it again updates in place.
# The first time, if a local development sandbox (.sandbox/ter0music relative
# to this script or repo, or TER0_SANDBOX_DIR) exists and ~/.config/ter0music
# doesn't exist yet, its settings are copied over. Nothing is deleted.
set -euo pipefail

here="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
if [ -d "$here/ter0music/bin" ]; then
    src="$here/ter0music"
elif [ -d "$here/../desktop/build/compose/binaries/main/app/ter0music/bin" ]; then
    src="$here/../desktop/build/compose/binaries/main/app/ter0music"
else
    echo "No built ter0music next to this script. Build it first (see README)." >&2
    exit 1
fi

if pgrep -x ter0music >/dev/null; then
    echo "ter0music is running: quit it from the tray first." >&2
    exit 1
fi

dest="$HOME/.local/opt/ter0music"
echo "Installing to $dest"
mkdir -p "$HOME/.local/opt"
# Stage on the same filesystem. Leave the running version in place until
# the entire copy and desktop integration have succeeded.
stage="$(mktemp -d "$HOME/.local/opt/.ter0music.XXXXXXXX")"
finish() {
    if [ -d "$stage/previous" ] && [ ! -e "$dest" ]; then
        mv -T "$stage/previous" "$dest" || { echo "Previous version saved in $stage/previous" >&2; return 1; }
    fi
    rm -rf -- "$stage"
}
trap finish EXIT
cp -a "$src" "$stage/app"
if [ ! -x "$stage/app/bin/ter0music" ] || [ ! -s "$stage/app/lib/app/ter0music.cfg" ] || [ ! -x "$stage/app/lib/runtime/bin/ter0music" ]; then
    echo "Incomplete application. Keeping the previous version." >&2
    exit 1
fi

mkdir -p "$HOME/.local/bin"
# A small launcher: glibc keeps fewer memory pools (MALLOC_ARENA_MAX=2),
# which saves a good deal of RAM in a many-threaded Java app.
printf '#!/bin/sh\nexport MALLOC_ARENA_MAX=2\nexec "%s/bin/ter0music" "$@"\n' "$dest" > "$stage/launcher"
chmod +x "$stage/launcher"
mv -f "$stage/launcher" "$HOME/.local/bin/ter0music"

icon_dir="$HOME/.local/share/icons/hicolor/scalable/apps"
mkdir -p "$icon_dir"
icon_src="$here/ter0music.svg"
[ -f "$icon_src" ] || icon_src="$here/../desktop/src/main/resources/ter0music-icon.svg"
[ -f "$icon_src" ] && cp "$icon_src" "$icon_dir/ter0music.svg"

apps="$HOME/.local/share/applications"
mkdir -p "$apps"
cat > "$apps/ter0music.desktop" <<DESKTOP
[Desktop Entry]
Type=Application
Name=zer0play
GenericName=Music Player
Comment=Navidrome player
Exec=env MALLOC_ARENA_MAX=2 "$dest/bin/ter0music" %U
Icon=ter0music
Terminal=false
Categories=AudioVideo;Audio;Player;
MimeType=audio/mpeg;audio/flac;audio/mp4;audio/aac;audio/ogg;audio/opus;audio/x-opus+ogg;audio/wav;audio/x-wav;audio/aiff;audio/x-aiff;
StartupWMClass=ter0music
DESKTOP

sandbox=""
if [ -n "${TER0_SANDBOX_DIR:-}" ]; then
    sandbox="$TER0_SANDBOX_DIR"
elif [ -d "$here/.sandbox/ter0music" ]; then
    sandbox="$here/.sandbox/ter0music"
elif [ -d "$here/../.sandbox/ter0music" ]; then
    sandbox="$here/../.sandbox/ter0music"
elif [ -d "$here/../../.sandbox/ter0music" ]; then
    sandbox="$here/../../.sandbox/ter0music"
fi
if [ -n "$sandbox" ]; then
    for kind in config data cache; do
        case $kind in
            config) real="${XDG_CONFIG_HOME:-$HOME/.config}/ter0music" ;;
            data) real="${XDG_DATA_HOME:-$HOME/.local/share}/ter0music" ;;
            cache) real="${XDG_CACHE_HOME:-$HOME/.cache}/ter0music" ;;
        esac
        if [ -d "$sandbox/$kind/ter0music" ] && [ ! -e "$real" ]; then
            echo "Copying your $kind from the sandbox to $real"
            mkdir -p "$(dirname "$real")"
            cp -a "$sandbox/$kind/ter0music" "$real"
            rm -f "$real/instance.lock" "$real/instance.port"
        fi
    done
fi

# Exchange directories atomically where supported. On older systems the
# exit trap restores the previous directory if the second move fails.
if [ ! -d "$dest" ]; then
    mv -T "$stage/app" "$dest"
elif ! mv --exchange --no-copy -T "$stage/app" "$dest" 2>/dev/null; then
    mv -T "$dest" "$stage/previous"
    mv -T "$stage/app" "$dest"
fi

touch "$HOME/.local/share/icons/hicolor" || true
command -v update-desktop-database >/dev/null && update-desktop-database "$apps" >/dev/null 2>&1 || true
if [[ "${XDG_CURRENT_DESKTOP:-}" == *KDE* ]] && command -v kbuildsycoca6 >/dev/null; then
    timeout 5s kbuildsycoca6 --noincremental >/dev/null 2>&1 || true
fi
echo "Done. Start ter0music from the app menu (or run: ter0music)."
