/*
 * Path shim for the unprivileged Weston tree under ~/tools/x11.
 *
 * Weston and its modules are built with absolute paths (/usr/lib/...), but the
 * VM has no root and no X server. This preloaded library rewrites those paths
 * to the extracted tree and replaces the hard-coded xkbcomp call.
 *
 * Build:  cc -shared -fPIC -O2 -o xkbshim.so xkbshim.c -ldl
 * Rules:  REMAP_FROM / REMAP_TO, REMAP_FROM2 / REMAP_TO2,
 *         REMAP_FROM3 / REMAP_TO3, REMAP_FROM4 / REMAP_TO4
 *         XKBCOMP_REPLACEMENT
 */
#define _GNU_SOURCE
#include <dlfcn.h>
#include <stdarg.h>
#include <stdio.h>
#include <string.h>
#include <stdlib.h>

static const char *remap(const char *in, char *buf, size_t n) {
    const char *xkb = getenv("XKBCOMP_REPLACEMENT");
    if (in && xkb && strcmp(in, "/usr/bin/xkbcomp") == 0) {
        snprintf(buf, n, "%s", xkb);
        return buf;
    }
    static const char *suffixes[] = {"", "2", "3", "4"};
    for (int i = 0; in && i < 4; i++) {
        char fn[32], tn[32];
        snprintf(fn, sizeof fn, "REMAP_FROM%s", suffixes[i]);
        snprintf(tn, sizeof tn, "REMAP_TO%s", suffixes[i]);
        const char *from = getenv(fn);
        const char *to = getenv(tn);
        if (!from || !to) {
            continue;
        }
        const char *p = strstr(in, from);
        if (p) {
            snprintf(buf, n, "%.*s%s%s", (int) (p - in), in, to, p + strlen(from));
            return buf;
        }
    }
    return in;
}

void *dlopen(const char *file, int mode) {
    static void *(*real)(const char *, int);
    if (!real) {
        real = dlsym(RTLD_NEXT, "dlopen");
    }
    char buf[4096];
    return real(remap(file, buf, sizeof buf), mode);
}

FILE *fopen(const char *path, const char *mode) {
    static FILE *(*real)(const char *, const char *);
    if (!real) {
        real = dlsym(RTLD_NEXT, "fopen");
    }
    char buf[4096];
    return real(remap(path, buf, sizeof buf), mode);
}

int open(const char *path, int flags, ...) {
    static int (*real)(const char *, int, ...);
    if (!real) {
        real = dlsym(RTLD_NEXT, "open");
    }
    va_list args;
    va_start(args, flags);
    int mode = va_arg(args, int);
    va_end(args);
    char buf[4096];
    return real(remap(path, buf, sizeof buf), flags, mode);
}

int open64(const char *path, int flags, ...) {
    static int (*real)(const char *, int, ...);
    if (!real) {
        real = dlsym(RTLD_NEXT, "open64");
    }
    va_list args;
    va_start(args, flags);
    int mode = va_arg(args, int);
    va_end(args);
    char buf[4096];
    return real(remap(path, buf, sizeof buf), flags, mode);
}

static int run(const char *file, char *const argv[]) {
    static int (*real)(const char *, char *const *);
    if (!real) {
        real = dlsym(RTLD_NEXT, "execv");
    }
    char buf[4096];
    return real(remap(file, buf, sizeof buf), argv);
}

int execv(const char *file, char *const argv[]) { return run(file, argv); }
int execve(const char *file, char *const argv[], char *const envp[]) {
    static int (*real)(const char *, char *const *, char *const *);
    if (!real) {
        real = dlsym(RTLD_NEXT, "execve");
    }
    char buf[4096];
    return real(remap(file, buf, sizeof buf), argv, envp);
}
int system(const char *cmd) {
    static int (*real)(const char *);
    if (!real) {
        real = dlsym(RTLD_NEXT, "system");
    }
    char buf[8192];
    return real(remap(cmd, buf, sizeof buf));
}
