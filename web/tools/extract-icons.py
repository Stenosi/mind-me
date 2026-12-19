"""Builds extension/src/ui/icons.js: the SVG drawings of the icons the Android app uses for collections, plus a few
interface icons, so the extension shows exactly the same pictures.

The app takes its icons from Material Icons (androidx.compose.material:material-icons-*), which are shipped as compiled
classes. This script reads those classes with `javap` and turns the calls that draw each icon (moveTo, lineTo, curveTo...)
back into an SVG path. It needs the Gradle cache of the Android project on this computer and a JDK.

    python tools/extract-icons.py "<path to javap>"
"""
import glob
import os
import re
import subprocess
import sys
import tempfile
import zipfile

JAVAP = sys.argv[1] if len(sys.argv) > 1 else "javap"
CACHE = os.path.expanduser("~/.gradle/caches")

# key stored in the database -> (package folder, class name). Same list as IconCatalog.kt in the Android project.
COLLECTION_ICONS = {
    "book": ("outlined", "Book"), "bookmark": ("outlined", "BookmarkBorder"), "briefcase": ("outlined", "WorkOutline"),
    "calendar": ("outlined", "CalendarMonth"), "camera": ("outlined", "PhotoCamera"), "car": ("outlined", "DirectionsCar"),
    "cart": ("outlined", "ShoppingCart"), "clothing": ("outlined", "Checkroom"), "cloud": ("outlined", "Cloud"),
    "code": ("outlined", "Code"), "coffee": ("outlined", "Coffee"), "computer": ("outlined", "DesktopWindows"), "fitness": ("outlined", "FitnessCenter"),
    "folder": ("outlined", "Folder"), "game": ("outlined", "SportsEsports"), "gift": ("outlined", "CardGiftcard"),
    "globe": ("outlined", "Language"), "headphones": ("outlined", "Headphones"), "health": ("outlined", "MedicalServices"),
    "heart": ("outlined", "FavoriteBorder"), "home": ("outlined", "Home"), "idea": ("outlined", "Lightbulb"),
    "laptop": ("outlined", "Laptop"), "laugh": ("outlined", "SentimentVerySatisfied"), "moon": ("outlined", "DarkMode"), "palette": ("outlined", "Palette"),
    "phone": ("outlined", "Smartphone"), "restaurant": ("outlined", "Restaurant"), "school": ("outlined", "School"),
    "star": ("outlined", "StarBorder"), "sun": ("outlined", "LightMode"), "travel": ("outlined", "Luggage"),
    "window": ("outlined", "Window"),
    # keys the picker no longer offers but existing collections may still use
    "plane": ("outlined", "Flight"), "flag": ("outlined", "Flag"), "bike": ("outlined", "DirectionsBike"),
    "money": ("outlined", "Payments"), "music": ("outlined", "LibraryMusic"), "film": ("outlined", "Movie"),
    "partner": ("outlined", "People"), "pin": ("outlined", "Place"), "leaf": ("outlined", "Eco"),
}
# Icons of the interface (the same ones the Android screens use).
UI_ICONS = {
    "settings": ("filled", "Settings"),
    "sync": ("filled", "Sync"),
    "back": ("automirrored/filled", "ArrowBack"),
    "keyboard": ("outlined", "Keyboard"),
}
# From Google's Material Symbols, embedded in DeployedCodeIcon.kt (its own viewBox starts at y = -960).
DEPLOYED_CODE = ("0 -960 960 960", "M440-183v-274L200-596v274l240 139Zm80 0 240-139v-274L520-457v274Zm-40-343 237-137-237-137-237 137 237 137ZM160-252q-19-11-29.5-29T120-321v-318q0-22 10.5-40t29.5-29l280-161q19-11 40-11t40 11l280 161q19 11 29.5 29t10.5 40v318q0 22-10.5 40T800-252L520-91q-19 11-40 11t-40-11L160-252Zm320-228Z")

# PathBuilder method -> SVG command
COMMANDS = {
    "moveTo": "M", "moveToRelative": "m", "lineTo": "L", "lineToRelative": "l",
    "horizontalLineTo": "H", "horizontalLineToRelative": "h", "verticalLineTo": "V", "verticalLineToRelative": "v",
    "curveTo": "C", "curveToRelative": "c", "reflectiveCurveTo": "S", "reflectiveCurveToRelative": "s",
    "quadTo": "Q", "quadToRelative": "q", "reflectiveQuadTo": "T", "reflectiveQuadToRelative": "t",
    "arcTo": "A", "arcToRelative": "a", "close": "Z",
}


def jars():
    found = glob.glob(os.path.join(CACHE, "**", "material-icons-*-release-runtime.jar"), recursive=True)
    if not found:
        sys.exit("material-icons jars not found in the Gradle cache")
    return found


def find_class(package, name, archives):
    path = f"androidx/compose/material/icons/{package}/{name}Kt.class"
    for archive in archives:
        if path in archive.namelist():
            return archive, path
    sys.exit(f"missing class {path}")


def number(value):
    text = f"{value:.4f}".rstrip("0").rstrip(".")
    return "0" if text in ("", "-0") else text


def disassemble(archive, path, workdir):
    archive.extract(path, workdir)
    out = subprocess.run([JAVAP, "-c", "-p", "-constants", os.path.join(workdir, path)], capture_output=True, text=True, check=True)
    return out.stdout


def path_data(code):
    """The SVG path (and fill rule) for the icon described by javap's listing of one class."""
    parts = []
    even_odd = False
    args = []
    for line in code.splitlines():
        text = line.strip()
        if "PathBuilder" in text and text.split(":", 1)[-1].lstrip().startswith("new"):
            args = []
            continue
        m = re.match(r"\d+: (\w+)\s*(.*)", text)
        if not m:
            continue
        op, rest = m.groups()
        if "getEvenOdd" in rest:
            even_odd = True
        if op.startswith("aload"):
            args = []
        elif op in ("ldc", "ldc_w"):
            f = re.search(r"// float (\S+?)f?$", rest)
            if f:
                args.append(float(f.group(1)))
        elif op in ("fconst_0", "fconst_1", "fconst_2"):
            args.append(float(op[-1]))
        elif op in ("iconst_0", "iconst_1"):
            args.append(int(op[-1]))
        elif op.startswith("invoke"):
            call = re.search(r"PathBuilder\.(\w+):\(([^)]*)\)", rest)
            if not call:
                continue
            name, signature = call.groups()
            if name not in COMMANDS:
                continue
            wanted = len(re.findall(r"[FZ]", signature))
            if len(args) != wanted:
                sys.exit(f"{name}: expected {wanted} arguments, found {args}")
            if name in ("arcTo", "arcToRelative"):
                rx, ry, theta, more, positive, x, y = args
                values = [rx, ry, theta, int(more), int(positive), x, y]
            else:
                values = args
            parts.append(COMMANDS[name] + " ".join(number(v) if isinstance(v, float) else str(v) for v in values))
            args = []
    return "".join(parts), even_odd


def main():
    archives = [zipfile.ZipFile(j) for j in jars()]
    icons = {}
    with tempfile.TemporaryDirectory() as workdir:
        for table in (COLLECTION_ICONS, UI_ICONS):
            for key, (package, name) in table.items():
                archive, path = find_class(package, name, archives)
                d, even_odd = path_data(disassemble(archive, path, workdir))
                if not d:
                    sys.exit(f"no drawing found for {key}")
                icons[key] = ("0 0 24 24", d, even_odd)
    icons["deployed_code"] = (DEPLOYED_CODE[0], DEPLOYED_CODE[1], False)

    ordered = sorted(icons)
    lines = [
        "// Generated by tools/extract-icons.py from Material Icons (Apache License 2.0), the icons of the Android app.",
        "// Do not edit by hand. [key stored in the collection] -> [viewBox, path].",
        "export const ICONS = {",
    ]
    for key in ordered:
        view, d, even_odd = icons[key]
        extra = ', evenOdd: true' if even_odd else ''
        lines.append(f'  {key}: {{ view: "{view}", d: "{d}"{extra} }},')
    lines += ["};", ""]
    target = os.path.join(os.path.dirname(__file__), "..", "extension", "src", "ui", "icons.js")
    with open(target, "w", encoding="utf-8", newline="\n") as f:
        f.write("\n".join(lines))
    print(f"{len(icons)} icons written to {os.path.normpath(target)}")


if __name__ == "__main__":
    main()
