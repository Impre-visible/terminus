#!/usr/bin/env python3
"""Translation pipeline: i18n/<lang>/<namespace>.json -> native iOS and Android resources.

Source format (one flat JSON object per namespace and language):
  "terminus.home.title": "Terminus"
  "terminus.trip.via": "via {stops}"                    named placeholders, always strings...
  "common.stops": {"one": "{count} stop", "other": "{count} stops"}   ...except {count}, an integer
                                                         (plural values must use {count})

English (en) is the source language. Every language must have exactly the same keys and
placeholders. Generated, committed outputs (do not edit by hand):
  apps/ios/<App>/Resources/Localizable.xcstrings   String Catalog (common + app namespace)
  apps/ios/<App>/Resources/InfoPlist.xcstrings     keys "<app>.infoplist.<PlistKey>"
  apps/ios/<App>/Sources/L10n.swift                typed accessors: L10n.homeTitle, L10n.stops(count:)
  apps/android/<app>/src/main/res/values[-xx]/strings.xml   (dots become underscores)
  apps/android/<app>/src/main/kotlin/.../I18n.kt   lookups by code for modes and markers

Language folders use BCP 47 codes as iOS does (fr, pt, zh-Hans...). Plural objects use the CLDR
categories of their language (zero, one, two, few, many, other), "other" is always required.

Usage: python3 scripts/i18n.py               regenerate
       python3 scripts/i18n.py --check       fail if outputs are stale or translations inconsistent
       python3 scripts/i18n.py --validate    only validate the JSON sources, write nothing
"""
import json, os, re, sys
from xml.sax.saxutils import escape

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SOURCE = "en"
APPS = {
    "Terminus": {"ns": "terminus", "android": "terminus", "pkg": "dev.chevrier.terminus", "kt_pkg": "dev.chevrier.terminus.app",
                 "kt_dir": "apps/android/terminus/src/main/kotlin/dev/chevrier/terminus/app"},
    "Recorder": {"ns": "recorder", "android": "recorder", "pkg": "dev.chevrier.terminus.recorder", "kt_pkg": "dev.chevrier.terminus.recorder",
                 "kt_dir": "apps/android/recorder/src/main/kotlin/dev/chevrier/terminus/recorder"},
}
PLURAL_CATEGORIES = {"zero", "one", "two", "few", "many", "other"}
PLACEHOLDER = re.compile(r"\{([a-zA-Z][a-zA-Z0-9_]*)\}")


def load():
    langs = sorted(d for d in os.listdir(os.path.join(ROOT, "i18n")) if os.path.isdir(os.path.join(ROOT, "i18n", d)))
    data = {}
    for lang in langs:
        data[lang] = {}
        folder = os.path.join(ROOT, "i18n", lang)
        for f in sorted(os.listdir(folder)):
            if not f.endswith(".json"):
                continue
            ns = f[:-5]
            entries = json.load(open(os.path.join(folder, f), encoding="utf-8"))
            for key, value in entries.items():
                if not key.startswith(ns + "."):
                    sys.exit(f"i18n/{lang}/{f}: key '{key}' must start with '{ns}.'")
                data[lang][key] = value
    return langs, data


def forms(value):
    return value if isinstance(value, dict) else {"other": value}


def placeholders(value):
    names = []
    for text in forms(value).values():
        for n in PLACEHOLDER.findall(text):
            if n not in names:
                names.append(n)
    return names


def validate(langs, data):
    errors = []
    src = data[SOURCE]
    for lang in langs:
        keys = set(data[lang])
        for k in sorted(set(src) - keys):
            errors.append(f"{lang}: missing key {k}")
        for k in sorted(keys - set(src)):
            errors.append(f"{lang}: unknown key {k} (not in {SOURCE})")
        for k in sorted(keys & set(src)):
            a, b = src[k], data[lang][k]
            if isinstance(a, dict) != isinstance(b, dict):
                errors.append(f"{lang}: {k} plural in one language only")
            if isinstance(b, dict) and "other" not in b:
                errors.append(f"{lang}: {k} needs an 'other' form")
            if isinstance(b, dict) and set(b) - PLURAL_CATEGORIES:
                errors.append(f"{lang}: {k} has unknown plural categories {sorted(set(b) - PLURAL_CATEGORIES)}")
            if set(placeholders(a)) != set(placeholders(b)):
                errors.append(f"{lang}: {k} placeholders {placeholders(b)} differ from {SOURCE} {placeholders(a)}")
            if isinstance(a, dict) and "count" not in placeholders(a):
                errors.append(f"{SOURCE}: {k} is plural and must use {{count}}")
    if errors:
        sys.exit("i18n errors:\n  " + "\n  ".join(errors))


def order(key, data):
    """Placeholder order is fixed by the English string; arguments are passed in that order."""
    return placeholders(data[SOURCE][key])


def to_format(text, names, ios):
    def repl(m):
        i = names.index(m.group(1)) + 1
        if m.group(1) == "count":
            return f"%{i}$lld" if ios else f"%{i}$d"
        return f"%{i}$@" if ios else f"%{i}$s"
    if not ios:
        text = text.replace("%", "%%")
    else:
        text = text.replace("%", "%%")
    return PLACEHOLDER.sub(repl, text)


def keys_for(app, data):
    ns = APPS[app]["ns"]
    return sorted(k for k in data[SOURCE] if k.startswith("common.") or k.startswith(ns + "."))


def xcstrings(app, langs, data, infoplist):
    ns = APPS[app]["ns"]
    strings = {}
    for key in keys_for(app, data):
        is_plist = key.startswith(f"{ns}.infoplist.")
        if is_plist != infoplist:
            continue
        names = order(key, data)
        name = key.split(".infoplist.")[1] if infoplist else key
        locs = {}
        for lang in langs:
            value = data[lang][key]
            if isinstance(value, dict):
                variations = {q: {"stringUnit": {"state": "translated", "value": to_format(t, names, True)}} for q, t in value.items()}
                locs[lang] = {"variations": {"plural": variations}}
            else:
                locs[lang] = {"stringUnit": {"state": "translated", "value": to_format(value, names, True)}}
        strings[name] = {"extractionState": "manual", "localizations": locs}
    return json.dumps({"sourceLanguage": SOURCE, "strings": strings, "version": "1.0"}, ensure_ascii=False, indent=2, sort_keys=True) + "\n"


def camel(key, ns):
    parts = key.split(".")
    if parts[0] == ns:
        parts = parts[1:]
    words = [w for p in parts for w in re.split(r"[_\-]", p) if w]
    return words[0] + "".join(w[:1].upper() + w[1:] for w in words[1:])


def swift(app, data):
    ns = APPS[app]["ns"]
    lines = [
        "// Generated by scripts/i18n.py from i18n/*.json. Do not edit.",
        "import Foundation",
        "",
        "enum L10n {",
        "    /// Lookup by key, for keys built at runtime (modes and markers from the shared module).",
        "    static func key(_ key: String) -> String { NSLocalizedString(key, comment: \"\") }",
        "",
        "    static func mode(_ code: String) -> String { key(\"common.mode.\" + code) }",
        "    static func marker(_ code: String) -> String { key(\"common.marker.\" + code) }",
        "    static func markerHint(_ code: String) -> String { key(\"common.marker_hint.\" + code) }",
        "",
    ]
    for key in keys_for(app, data):
        if f"{ns}.infoplist." in key:
            continue
        names = order(key, data)
        ident = camel(key, ns)
        if not names:
            lines.append(f"    static var {ident}: String {{ NSLocalizedString(\"{key}\", comment: \"\") }}")
        else:
            params = ", ".join(f"{n}: {'Int' if n == 'count' else 'String'}" for n in names)
            args = ", ".join(n for n in names)
            lines.append(f"    static func {ident}({params}) -> String {{")
            lines.append(f"        String.localizedStringWithFormat(NSLocalizedString(\"{key}\", comment: \"\"), {args})")
            lines.append("    }")
    lines.append("}")
    return "\n".join(lines) + "\n"


def android_escape(text):
    text = escape(text)
    return text.replace("\\", "\\\\").replace("'", "\\'").replace('"', '\\"').replace("\n", "\\n").replace("@", "\\@") if text else text


def strings_xml(app, lang, data):
    ns = APPS[app]["ns"]
    out = ['<?xml version="1.0" encoding="utf-8"?>', "<!-- Generated by scripts/i18n.py from i18n/*.json. Do not edit. -->", "<resources>"]
    for key in keys_for(app, data):
        if f"{ns}.infoplist." in key:
            continue
        names = order(key, data)
        name = key.replace(".", "_")
        value = data[lang][key]
        if isinstance(value, dict):
            out.append(f'    <plurals name="{name}">')
            for q, t in value.items():
                out.append(f'        <item quantity="{q}">{android_escape(to_format(t, names, False))}</item>')
            out.append("    </plurals>")
        else:
            fmt = to_format(value, names, False)
            formatted = "" if names else ' formatted="false"' if "%" in fmt else ""
            out.append(f'    <string name="{name}"{formatted}>{android_escape(fmt)}</string>')
    out.append("</resources>")
    return "\n".join(out) + "\n"


def kotlin(app, data):
    cfg = APPS[app]
    codes = lambda prefix: sorted(k[len(prefix):] for k in data[SOURCE] if k.startswith(prefix))
    lines = [
        "// Generated by scripts/i18n.py from i18n/*.json. Do not edit.",
        f"package {cfg['kt_pkg']}",
        "",
        # R lives in the Android namespace, which can differ from the package of this file.
        *([f"import {cfg['pkg']}.R", ""] if cfg["pkg"] != cfg["kt_pkg"] else []),
        "/** String resources by code, for modes and markers coming from the shared module. */",
        "object I18n {",
    ]
    for fn, prefix in (("mode", "common.mode."), ("marker", "common.marker."), ("markerHint", "common.marker_hint.")):
        lines.append(f"    fun {fn}(code: String): Int = when (code) {{")
        for c in codes(prefix):
            lines.append(f"        \"{c}\" -> R.string.{(prefix + c).replace('.', '_')}")
        lines.append("        else -> R.string.common_ok")
        lines.append("    }")
        lines.append("")
    lines[-1] = "}"
    return "\n".join(lines) + "\n"


def android_qualifier(lang):
    """BCP 47 code to Android resource qualifier: fr -> fr, pt-BR -> pt-rBR, zh-Hans -> b+zh+Hans."""
    parts = lang.split("-")
    if len(parts) == 1:
        return lang
    if len(parts) == 2 and len(parts[1]) == 2:
        return f"{parts[0]}-r{parts[1].upper()}"
    return "b+" + "+".join(parts)


def outputs(langs, data):
    files = {}
    for app, cfg in APPS.items():
        res = f"apps/ios/{app}/Resources"
        files[f"{res}/Localizable.xcstrings"] = xcstrings(app, langs, data, infoplist=False)
        if any(k.startswith(f"{cfg['ns']}.infoplist.") for k in data[SOURCE]):
            files[f"{res}/InfoPlist.xcstrings"] = xcstrings(app, langs, data, infoplist=True)
        files[f"apps/ios/{app}/Sources/L10n.swift"] = swift(app, data)
        for lang in langs:
            suffix = "" if lang == SOURCE else f"-{android_qualifier(lang)}"
            files[f"apps/android/{cfg['android']}/src/main/res/values{suffix}/strings.xml"] = strings_xml(app, lang, data)
        files[f"{cfg['kt_dir']}/I18n.kt"] = kotlin(app, data)
    return files


def main():
    check = "--check" in sys.argv
    langs, data = load()
    validate(langs, data)
    if "--validate" in sys.argv:
        print(f"i18n sources OK: {len(data[SOURCE])} keys, languages {', '.join(langs)}")
        return
    stale = []
    for path, content in outputs(langs, data).items():
        full = os.path.join(ROOT, path)
        current = open(full, encoding="utf-8").read() if os.path.exists(full) else None
        if current == content:
            continue
        if check:
            stale.append(path)
        else:
            os.makedirs(os.path.dirname(full), exist_ok=True)
            open(full, "w", encoding="utf-8").write(content)
            print("wrote", path)
    if stale:
        sys.exit("Generated translation files are stale, run python3 scripts/i18n.py:\n  " + "\n  ".join(stale))
    if check:
        print(f"i18n OK: {len(data[SOURCE])} keys, languages {', '.join(langs)}")


if __name__ == "__main__":
    main()
