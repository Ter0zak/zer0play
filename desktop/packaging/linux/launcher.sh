#!/bin/sh
# POSIX launcher replacing jpackage's native Linux ELF launcher (JDK-8380085).
# Parses lib/app/<name>.cfg and execs lib/runtime/bin/<name> directly so the
# JVM starts without jpackage's pipe serialization while keeping /proc/<pid>/comm
# set to <name>.
set -eu

self=$0
case "$self" in
    */*) ;;
    *) self=$(command -v -- "$self" 2>/dev/null || printf '%s' "./$self") ;;
esac
case "$self" in
    */*) ;;
    *) self="./$self" ;;
esac
while [ -L "$self" ]; do
    dir_part=${self%/*}
    dir_part=$(CDPATH='' cd -- "${dir_part:-/}" && pwd)
    link=$(readlink -- "$self") || break
    case "$link" in
        /*) self=$link ;;
        *) self="$dir_part/$link" ;;
    esac
done

dir_part=${self%/*}
bin_dir=$(CDPATH='' cd -- "${dir_part:-/}" && pwd)
app_name=${self##*/}
self="$bin_dir/$app_name"
root_dir=${bin_dir%/*}
app_dir="$root_dir/lib/app"
cfg="$app_dir/$app_name.cfg"
runtime_bin="$root_dir/lib/runtime/bin/$app_name"

if [ ! -x "$runtime_bin" ]; then
    printf '%s: missing bundled JVM launcher: %s\n' "$app_name" "$runtime_bin" >&2
    exit 1
fi
if [ ! -r "$cfg" ]; then
    printf '%s: missing application config: %s\n' "$app_name" "$cfg" >&2
    exit 1
fi

replace_token() {
    _str=$1
    _tok=$2
    _rep=$3
    _res=
    while :; do
        case "$_str" in
            *"$_tok"*)
                _res="${_res}${_str%%"$_tok"*}${_rep}"
                _str=${_str#*"$_tok"}
                ;;
            *)
                _res="${_res}${_str}"
                break
                ;;
        esac
    done
    EXPANDED=$_res
}

expand_vars() {
    replace_token "$1" '$APPDIR' "$app_dir"
    replace_token "$EXPANDED" '$ROOTDIR' "$root_dir"
    replace_token "$EXPANDED" '$BINDIR' "$bin_dir"
}

argc=$#
set -- "$@" "-Djpackage.app-path=$self"

classpath=
main_class=
section=
cr=$(printf '\r')

while IFS= read -r line || [ -n "$line" ]; do
    line=${line%"$cr"}
    case "$line" in
        "" | "#"* | ";"*) continue ;;
        "[Application]") section=Application; continue ;;
        "[JavaOptions]") section=JavaOptions; continue ;;
        "[ArgOptions]") section=ArgOptions; continue ;;
        "["*"]") section=other; continue ;;
    esac
    case "$section" in
        Application)
            case "$line" in
                app.classpath=*)
                    expand_vars "${line#app.classpath=}"
                    classpath=${classpath:+$classpath:}$EXPANDED
                    ;;
                app.mainclass=*)
                    main_class=${line#app.mainclass=}
                    ;;
            esac
            ;;
        JavaOptions)
            case "$line" in
                java-options=*)
                    expand_vars "${line#java-options=}"
                    set -- "$@" "$EXPANDED"
                    ;;
            esac
            ;;
    esac
done < "$cfg"

if [ -z "$main_class" ]; then
    printf '%s: missing app.mainclass in %s\n' "$app_name" "$cfg" >&2
    exit 1
fi

if [ -n "$classpath" ]; then
    set -- "$@" -cp "$classpath"
fi
set -- "$@" "$main_class"

while [ "$argc" -gt 0 ]; do
    set -- "$@" "$1"
    shift
    argc=$((argc - 1))
done

exec "$runtime_bin" "$@"
