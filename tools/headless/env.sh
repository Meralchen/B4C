# Environment for the headless Minecraft client: Weston (pixman) on Wayland,
# Mesa llvmpipe as the GL driver. Source it, then start weston and runClient.
#
#   tools/headless/setup.sh          # builds the shim, starts weston, checks it
#   . tools/headless/env.sh          # for a client run in the same shell
export X11="$HOME/tools/x11"
export JAVA_HOME="$HOME/tools/jdk-21.0.13.1+2"
export LD_LIBRARY_PATH="$X11/usr/lib/x86_64-linux-gnu:$X11/usr/lib/x86_64-linux-gnu/weston"
export XDG_RUNTIME_DIR=/tmp/xdg
export WAYLAND_DISPLAY="${WAYLAND_DISPLAY:-wayland-1}"
export LIBGL_ALWAYS_SOFTWARE=1
export GALLIUM_DRIVER=llvmpipe
export XKB_CONFIG_ROOT="$X11/usr/share/X11/xkb"
unset DISPLAY
# Weston is built for /usr/lib paths; the shim rewrites them to $X11.
export LD_PRELOAD="$HOME/tools/headless/xkbshim.so"
export REMAP_FROM=/usr/lib/x86_64-linux-gnu/libweston-13
export REMAP_TO="$X11/usr/lib/x86_64-linux-gnu/libweston-13"
export REMAP_FROM2=/usr/lib/x86_64-linux-gnu/weston
export REMAP_TO2="$X11/usr/lib/x86_64-linux-gnu/weston"
export REMAP_FROM3=/usr/libexec
export REMAP_TO3="$X11/usr/libexec"
export REMAP_FROM4=/usr/share/weston
export REMAP_TO4="$X11/usr/share/weston"
export XKBCOMP_REPLACEMENT="$X11/usr/bin/xkbcomp"
export LIBGL_DRIVERS_PATH="$X11/usr/lib/x86_64-linux-gnu/dri"
export __EGL_VENDOR_LIBRARY_FILENAMES="$X11/usr/share/glvnd/egl_vendor.d/50_mesa.json"
