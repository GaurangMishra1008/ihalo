#!/usr/bin/env python3
"""Builds the iHalo website into site/ (a plain static site for GitHub Pages).

Turns src/guide-*.md into HTML pages, writes the landing page, and copies the AI setup file.
Set REPO to the GitHub repo the downloads come from ("owner/name"), then: python3 build.py
"""
import html
import os
import re
import shutil

REPO = os.environ.get("IHALO_REPO", "GaurangMishra1008/ihalo")
VERSION = "0.1.0 Beta"


def _stamp(name):
    """A short hash of a file, added to its link so browsers load a changed file instead of an old cached copy."""
    import hashlib
    with open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "src", name), "rb") as f:
        return name + "?v=" + hashlib.md5(f.read()).hexdigest()[:8]
HERE = os.path.dirname(os.path.abspath(__file__))
SITE = os.path.abspath(os.environ.get("IHALO_OUT", os.path.join(HERE, "site")))  # the repo builds into ../docs for GitHub Pages

GUIDES = [
    ("guide-en", "English", "en", "Set up your Fire TV Stick"),
    ("guide-hi", "हिंदी", "hi", "अपना Fire TV Stick सेट कीजिए"),
    ("guide-hinglish", "Hinglish", "en-IN", "Apna Fire TV Stick setup karo"),
]


def inline(text):
    """Bold, inline code and links, on already-escaped text."""
    parts = re.split(r"(`[^`]+`)", text)
    out = []
    for p in parts:
        if p.startswith("`") and p.endswith("`") and len(p) > 1:
            out.append("<code>" + html.escape(p[1:-1]) + "</code>")
            continue
        p = html.escape(p, quote=False)
        p = re.sub(r"\*\*(.+?)\*\*", r"<strong>\1</strong>", p)

        def link(m):
            label, url = m.group(1), m.group(2)
            ext = url.startswith("http")
            attrs = ' target="_blank" rel="noopener"' if ext else ""
            return f'<a href="{html.escape(url)}"{attrs}>{label}</a>'

        p = re.sub(r"\[([^\]]+)\]\(([^)]+)\)", link, p)
        out.append(p)
    return "".join(out)


def markdown(md):
    """The small subset of Markdown the guides use: headings, paragraphs, lists, code blocks, tables."""
    lines = md.split("\n")
    out, i = [], 0
    while i < len(lines):
        line = lines[i]
        if line.startswith("```"):
            i += 1
            code = []
            while i < len(lines) and not lines[i].startswith("```"):
                code.append(lines[i])
                i += 1
            i += 1
            body = html.escape("\n".join(code))
            out.append(f'<div class="code"><pre><code>{body}</code></pre><button class="copy" type="button">Copy</button></div>')
            continue
        m = re.match(r"(#{1,3}) (.*)", line)
        if m:
            level = len(m.group(1))
            text = inline(m.group(2))
            anchor = re.sub(r"[^a-z0-9]+", "-", m.group(2).lower()).strip("-")
            out.append(f'<h{level} id="{anchor}">{text}</h{level}>')
            i += 1
            continue
        if line.startswith("| "):
            rows = []
            while i < len(lines) and lines[i].startswith("|"):
                rows.append([c.strip() for c in lines[i].strip().strip("|").split("|")])
                i += 1
            head, body = rows[0], [r for r in rows[1:] if not set("".join(r)) <= set("-: ")]
            t = '<div class="table"><table><thead><tr>' + "".join(f"<th>{inline(c)}</th>" for c in head) + "</tr></thead><tbody>"
            t += "".join("<tr>" + "".join(f"<td>{inline(c)}</td>" for c in r) + "</tr>" for r in body)
            out.append(t + "</tbody></table></div>")
            continue
        if re.match(r"\d+\. ", line) or line.startswith("- "):
            ordered = bool(re.match(r"\d+\. ", line))
            items = []
            while i < len(lines) and (re.match(r"\d+\. ", lines[i]) or lines[i].startswith("- ")):
                items.append(re.sub(r"^(\d+\. |- )", "", lines[i]))
                i += 1
            tag = "ol" if ordered else "ul"
            out.append(f"<{tag}>" + "".join(f"<li>{inline(x)}</li>" for x in items) + f"</{tag}>")
            continue
        if line.strip():
            para = [line]
            i += 1
            while i < len(lines) and lines[i].strip() and not re.match(r"(#|```|\| |\d+\. |- )", lines[i]):
                para.append(lines[i])
                i += 1
            out.append("<p>" + inline(" ".join(para)) + "</p>")
            continue
        i += 1
    return "\n".join(out)


def page(title, lang, body, active):
    nav = "".join(
        f'<a href="{slug}.html"{" class=on" if slug == active else ""}>{html.escape(name)}</a>' for slug, name, _, _ in GUIDES
    )
    return f"""<!DOCTYPE html>
<html lang="{lang}">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>{html.escape(title)} · iHalo</title>
<meta name="description" content="An Apple TV-style home screen and one-click cleanup for the Fire TV Stick. No root. Free.">
<link rel="stylesheet" href="{_stamp('style.css')}">
<link rel="icon" href="img/halo.svg">
</head>
<body>
<header class="bar"><a class="logo" href="index.html"><span class="halo"></span>iHalo</a>
<nav>{nav}</nav></header>
<main class="guide">
{body}
</main>
<footer>iHalo {VERSION} · Not made by or affiliated with Amazon. · <a href="index.html#credits">Credits</a></footer>
<script src="site.js"></script>
</body>
</html>
"""


def main():
    os.makedirs(SITE, exist_ok=True)
    for slug, name, lang, title in GUIDES:
        with open(os.path.join(HERE, "src", slug + ".md"), encoding="utf-8") as f:
            body = markdown(f.read().replace("{{REPO}}", REPO))
        with open(os.path.join(SITE, slug + ".html"), "w", encoding="utf-8") as f:
            f.write(page(title, lang, body, slug))
    with open(os.path.join(HERE, "src", "index.html"), encoding="utf-8") as f:
        index = f.read().replace("{{REPO}}", REPO).replace("{{VERSION}}", VERSION).replace('href="style.css"', 'href="' + _stamp("style.css") + '"').replace('src="site.js"', 'src="' + _stamp("site.js") + '"')
        index = re.sub(r'(src|poster)="((?:img|video)/[^"?]+)"', lambda m: m.group(1) + '="' + _stamp(m.group(2)) + '"', index)
    with open(os.path.join(SITE, "index.html"), "w", encoding="utf-8") as f:
        f.write(index)
    for name in ("style.css", "site.js"):
        shutil.copy(os.path.join(HERE, "src", name), os.path.join(SITE, name))
    with open(os.path.join(HERE, "..", "ihalo-pc", "iHalo-AI-Setup.md"), encoding="utf-8") as f:
        ai = f.read().replace("{{REPO}}", REPO)
    with open(os.path.join(SITE, "iHalo-AI-Setup.md"), "w", encoding="utf-8") as f:
        f.write(ai)
    shutil.copytree(os.path.join(HERE, "src", "img"), os.path.join(SITE, "img"), dirs_exist_ok=True)
    shutil.copytree(os.path.join(HERE, "src", "video"), os.path.join(SITE, "video"), dirs_exist_ok=True)
    open(os.path.join(SITE, ".nojekyll"), "w").close()  # GitHub Pages: serve the files as they are
    print("Built site/ for", REPO)


if __name__ == "__main__":
    main()
