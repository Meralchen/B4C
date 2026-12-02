"""Render the launcher scripts both pack builders ship.

The Windows script once went out as UTF-8 with LF-only line endings, which
cmd.exe mis-parses: it ran fragments of the block art as commands and passed an
empty `-Xms` to Java. This renderer keeps the template's bytes (a text read
would rewrite CRLF to LF), fills the placeholders, and refuses anything that
could break on Windows or that still has a placeholder left. One shared copy so
the two builders cannot drift apart again.
"""


def render(path, replacements):
    with open(path, "rb") as handle:
        data = handle.read()
    for key, value in replacements.items():
        data = data.replace(key.encode(), value.encode())
    try:
        data.decode("ascii")
    except UnicodeDecodeError:
        raise ValueError(
            "%s must be plain ASCII: cmd.exe mis-parses UTF-8 in launcher scripts" % path)
    if path.endswith(".bat") and data.replace(b"\r\n", b"").count(b"\n"):
        raise ValueError(
            "%s must use CRLF line endings: cmd.exe mis-parses LF-only batch files" % path)
    if b"__" in data:
        raise ValueError("%s still has an unfilled placeholder" % path)
    return data
