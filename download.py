#!/usr/bin/env python3
"""Collect manga pages into a numbered folder, from a web address or from a page saved in a browser."""

import io
import re
import shutil
import statistics
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
from collections import Counter
from html.parser import HTMLParser
from pathlib import Path

from PIL import Image

USER_AGENT = "Mozilla/5.0 (manga-voiceover)"
# Anything smaller is a button, an avatar or an advert rather than a page.
MIN_SIDE = 400
EXTENSIONS = {"JPEG": ".jpg", "MPO": ".jpg", "PNG": ".png", "WEBP": ".webp", "BMP": ".bmp"}
LAZY_ATTRIBUTES = ("data-src", "data-original", "data-lazy-src", "data-url", "src")
SCRIPTED_IMAGE = re.compile(r"""["'](https?:\\?/\\?/[^"'\s<>]+?\.(?:jpe?g|png|webp)(?:\?[^"'\s<>]*)?)["']""", re.I)
PAUSE = 0.3  # seconds between requests, to go easy on the site
SAVE_HINT = (
    "Open the address in your browser in the view that shows all pages, press Ctrl+S, "
    'save it as "Webpage, complete", and choose the saved .html file instead.'
)


class DownloadError(Exception):
    """The pages could not be fetched; the message is shown to the user."""


class PageParser(HTMLParser):
    """Collects, in document order, where each image may come from, and the links."""

    def __init__(self):
        super().__init__()
        self.images: list[list[str]] = []
        self.links: list[str] = []

    def handle_starttag(self, tag, attrs):
        attrs = dict(attrs)
        if tag == "img":
            sources = [attrs[name].strip() for name in LAZY_ATTRIBUTES if attrs.get(name)]
            sources = [source for source in sources if not source.startswith("data:")]
            if sources:
                self.images.append(sources)
        elif tag == "a" and attrs.get("href"):
            self.links.append(attrs["href"].strip())


def parse(html: str) -> PageParser:
    parser = PageParser()
    parser.feed(html)
    return parser


def decode(data: bytes, declared: str | None = None) -> str:
    found = re.search(rb"charset=[\"']?([\w-]+)", data[:4000])
    for charset in (declared, found.group(1).decode("ascii") if found else None, "utf-8"):
        try:
            if charset:
                return data.decode(charset)
        except (LookupError, UnicodeDecodeError):
            pass
    return data.decode("utf-8", errors="replace")


def fetch(url: str, referer: str | None = None) -> tuple[bytes, str | None]:
    """Download one address; returns the content and the text encoding the server named."""
    # Addresses may hold spaces or non-Latin letters.
    url = urllib.parse.quote(url, safe=":/?&=#%+@,;~!$'()*[]")
    headers = {"User-Agent": USER_AGENT}
    if referer:
        headers["Referer"] = referer
    problem = None
    for attempt in range(3):
        time.sleep(PAUSE if attempt == 0 else 3)
        try:
            with urllib.request.urlopen(urllib.request.Request(url, headers=headers), timeout=40) as response:
                return response.read(), response.headers.get_content_charset()
        except urllib.error.HTTPError as error:
            body = error.read(3000)
            if error.headers.get("cf-mitigated") or b"Just a moment" in body:
                raise DownloadError(
                    "This site checks for a real browser and refuses downloads by a program.\n" + SAVE_HINT
                )
            if error.code in (401, 403, 404, 410):
                raise DownloadError(f"The site answered {error.code} for {url}")
            problem = error
        except OSError as error:
            problem = error
    raise DownloadError(f"Could not download {url} ({problem})")


def as_page(data: bytes) -> tuple[str, int] | None:
    """The file extension and area if this is a picture big enough to be a manga page."""
    try:
        with Image.open(io.BytesIO(data)) as image:
            extension = EXTENSIONS.get(image.format)
            if extension and min(image.size) >= MIN_SIDE:
                return extension, image.width * image.height
    except Exception:
        pass
    return None


def number_pages(folder: Path, found: list[tuple[Path, str, int]], move: bool) -> int:
    """Put the pictures into the folder as 001, 002 ... leaving out banners.

    Pages of one manga are about the same size, so a much smaller picture is an advert.
    """
    if not found:
        return 0
    usual = statistics.median(area for _, _, area in found)
    count = 0
    for file, extension, area in found:
        if area >= usual / 2:
            count += 1
            destination = folder / f"{count:03}{extension}"
            if move:
                file.replace(destination)
            else:
                shutil.copyfile(file, destination)
        elif move:
            file.unlink()
    return count


def slug(name: str) -> str:
    name = re.sub(r"\.(html?|php)$", "", name, flags=re.I)
    name = re.sub(r"[^\w.-]+", "-", name).strip("-.")
    return name[:60].strip("-.") or "manga"


def prepare(source: str, name: str, target: Path | None) -> tuple[Path, Path, bool]:
    """Pick the folder; say whether it already holds the pages of this same source."""
    folder = target or Path.home() / "Manga" / slug(name)
    marker = folder / "source.txt"
    done = marker.exists() and marker.read_text(encoding="utf-8").strip() == source
    return folder, marker, done


def page_number(link: str, start: urllib.parse.SplitResult) -> int:
    parts = urllib.parse.urlsplit(link)
    if (parts.netloc, parts.path) != (start.netloc, start.path):
        return 0
    number = urllib.parse.parse_qs(parts.query).get("page", [""])[0]
    return int(number) if number.isdigit() else 0


def read_listing(url: str, referer: str | None = None) -> tuple[list[str], list[str]]:
    """Image addresses and links of one web page, made absolute, in document order."""
    data, charset = fetch(url, referer)
    html = decode(data, charset)
    page = parse(html)
    images = [urllib.parse.urljoin(url, sources[0]) for sources in page.images]
    # Some readers keep the page list in a script instead of the page itself.
    images += [found.replace("\\/", "/") for found in SCRIPTED_IMAGE.findall(html)]
    links = [urllib.parse.urljoin(url, link) for link in page.links]
    return list(dict.fromkeys(images)), links


def from_url(url: str, target: Path | None = None, log=print) -> Path:
    """Download every page of the manga at this address; returns the folder."""
    start = url.split("#")[0]
    parts = urllib.parse.urlsplit(start)
    if parts.scheme not in ("http", "https") or not parts.netloc:
        raise DownloadError(f"Not a web address: {url}")
    folder, marker, done = prepare(start, Path(parts.path).name or parts.netloc, target)
    if done:
        log(f"Download skipped, the pages are already in {folder}")
        return folder

    log(f"Downloading from {parts.netloc} ...")
    images, links = read_listing(start)
    folder.mkdir(parents=True, exist_ok=True)
    last = max((page_number(link, parts) for link in links), default=0)
    found: list[tuple[Path, str, int]] = []
    seen: set[str] = set()

    def save(addresses: list[str], referer: str) -> None:
        for address in addresses:
            if address in seen:
                continue
            seen.add(address)
            try:
                data, _ = fetch(address, referer)
            except DownloadError:
                continue  # a broken advert or counter must not stop the pages
            page = as_page(data)
            if page:
                file = folder / f"download-{len(found) + 1:03}.part"
                file.write_bytes(data)
                found.append((file, *page))
                log(f"Downloaded picture {len(found)}")

    try:
        save(images, start)
        if last > len(found):
            # One page per address (?page=2, ?page=3 ...): start again and walk through them.
            for file, _, _ in found:
                file.unlink()
            found.clear()
            seen.clear()
            base = urllib.parse.urlunsplit((parts.scheme, parts.netloc, parts.path, "", ""))
            addresses = [f"{base}?page={number}" for number in range(1, last + 1)]
            listings = [read_listing(address, start)[0] for address in addresses]
            # Pictures shown on many pages are the site's own design, not the manga.
            shown = Counter(image for listing in listings for image in listing)
            for address, listing in zip(addresses, listings):
                save([image for image in listing if shown[image] < 3], address)
        saved = number_pages(folder, found, move=True)
    finally:
        for file in folder.glob("download-*.part"):
            file.unlink()

    if not saved:
        raise DownloadError(f"No manga pages were found at {url}\n{SAVE_HINT}")
    marker.write_text(start + "\n", encoding="utf-8")
    log(f"{saved} pages saved in {folder}")
    return folder


def from_saved(html_file: str, target: Path | None = None, log=print) -> Path:
    """Collect the pages of a web page saved from a browser as "Webpage, complete"."""
    saved_page = Path(html_file).expanduser().resolve()
    if not saved_page.is_file():
        raise DownloadError(f"Not a file: {html_file}")
    if saved_page.suffix.lower() not in (".html", ".htm"):
        raise DownloadError('Save the page as "Webpage, complete" (.html with a folder), not as a single file.')
    folder, marker, done = prepare(str(saved_page), saved_page.stem, target)
    if done:
        log(f"The pages are already in {folder}")
        return folder

    found: list[tuple[Path, str, int]] = []
    used: set[Path] = set()
    for sources in parse(decode(saved_page.read_bytes())).images:
        for source in sources:
            local = saved_page.parent / urllib.parse.unquote(source.split("?")[0].split("#")[0])
            if local in used or not local.is_file():
                continue
            used.add(local)
            page = as_page(local.read_bytes())
            if page:
                found.append((local, *page))
            break
    if found:
        folder.mkdir(parents=True, exist_ok=True)
    saved = number_pages(folder, found, move=False)
    if not saved:
        raise DownloadError(
            f"No manga pages were found next to {saved_page.name}. Scroll to the end of the page in the "
            'browser so every picture loads, then save again as "Webpage, complete".'
        )
    marker.write_text(str(saved_page) + "\n", encoding="utf-8")
    log(f"{saved} pages collected in {folder}")
    return folder


if __name__ == "__main__":
    try:
        source = sys.argv[1]
        target = Path(sys.argv[2]) if len(sys.argv) > 2 else None
        (from_url if re.match(r"https?://", source) else from_saved)(source, target)
    except IndexError:
        sys.exit("Usage: python download.py <web address or saved .html file> [folder]")
    except DownloadError as error:
        sys.exit(str(error))
