"""Gathers the licence texts of everything inside the APK into android/res/raw/licenses.txt, which the app shows
(About > Third-party notices). Run it again when a library or a crate is added or updated.

  python tools/notices.py path/to/the/engine

A part is "=== name | licence | where it comes from" and its text. Needs cargo (for the list of crates, with the
versions of Cargo.lock) and the crates already fetched; the network is not used."""
import json, pathlib, re, subprocess, sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
ENGINE = pathlib.Path(sys.argv[1]).resolve()
TP, ATP = ENGINE / 'third_party', ENGINE / 'android/third_party'
NOTICE = re.compile(r"Permission is hereby granted|Redistribution and use in|provided 'as-is'|Permission to use, copy|warranty is expressed", re.I)


def read(p):
    return p.read_text(encoding='utf-8', errors='replace').replace('\r\n', '\n').replace('\f', '').strip('\n')


def bare(comment):
    """A C comment without its stars."""
    t = re.sub(r'^/\*+|\*+/$', '', comment.strip())
    return '\n'.join(re.sub(r'^\s*\*? ?', '', l).rstrip() for l in t.split('\n')).strip('\n')


def notices_in(folder, but=()):
    """The licences written at the head of source files (parts taken from elsewhere), each once."""
    seen, out = set(), []
    for f in sorted(folder.rglob('*.[ch]')):
        if any(b in f.as_posix() for b in but):
            continue
        for c in re.findall(r'/\*.*?\*/', read(f)[:12000], re.S):
            if not NOTICE.search(c):
                continue
            t = bare(c)
            key = re.sub(r'\W+', '', t)
            if key not in seen:
                seen.add(key)
                out.append(f'[{f.relative_to(folder).as_posix()}]\n{t}')
    return '\n\n'.join(out)


def holders(folder):
    """The copyright lines of a library's sources, each holder once with all their years."""
    who = {}
    for f in sorted(folder.rglob('*.[ch]')):
        for y, n in re.findall(r'Copyright (?:\([cC]\)|©) ?([\d][\d, -]*)[, ]+([A-Z"][^\n*]*)', read(f)[:4000]):
            n = re.sub(r'[ ,.]*All Rights Reserved.*', '', n, flags=re.I).strip(' ,.')
            n = re.sub(r'\s*<.*?>', '', n)
            who.setdefault(n, set()).update(int(x) for x in re.findall(r'\d{4}', y))
    return '\n'.join(f'Copyright (C) {min(y)}{"-%d" % max(y) if max(y) > min(y) else ""} {n}' for n, y in sorted(who.items()) if y)


parts = []


def part(name, licence, origin, *texts):
    parts.append(f'=== {name} | {licence} | {origin}\n' + '\n\n'.join(t for t in texts if t))


part('Hiramasa', 'GPL-3.0-or-later', 'https://github.com/ushiushim0/Hiramasa',
     'Copyright (C) 2026 ushiushim0\n\nThis program is free software: you can redistribute it and/or modify it under the terms of the GNU General '
     'Public License as published by the Free Software Foundation, either version 3 of the License, or (at your option) any later version.\n\n'
     'This program is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY; without even the implied warranty of '
     'MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU General Public License for more details (its text is in this list).\n\n'
     'The complete source code of the app and of the changed libraries is at the address above and at the addresses of the parts below.')
part('Henge, as hamachi-engine (changed)', 'GPL-2.0-or-later', 'https://github.com/Leviidev/Henge, https://github.com/ushiushim0/hamachi-engine',
     'The engine: a fork of Henge by Leviidev, changed for Android by ushiushim0 since 2026. The text of version 2 of the GNU General Public License is in this list.')
part('metal2vulkan (changed)', 'GPL-2.0-or-later OR LGPL-3.0-or-later', 'https://github.com/steelbrain/metal2vulkan, https://github.com/ushiushim0/metal2vulkan',
     'Metal to Vulkan translation by steelbrain and contributors, changed by ushiushim0 since 2026. The licences\' texts are in this list.')
for n, lic in (('idevicerestore', 'LGPL-3.0'), ('libimobiledevice', 'LGPL-2.1-or-later'), ('libimobiledevice-glue', 'LGPL-2.1-or-later'),
               ('libirecovery', 'LGPL-2.1'), ('libplist', 'LGPL-2.1-or-later'), ('libtatsu', 'LGPL-2.1-or-later'), ('libusbmuxd', 'LGPL-2.1-or-later'),
               ('usbmuxd', 'GPL-2.0 or GPL-3.0')):
    extra = notices_in(TP / n)
    part(n, lic, f'https://github.com/libimobiledevice/{n}', holders(TP / n), 'The text of the licence is in this list.',
         extra and 'Parts of it come with these notices:\n\n' + extra)
part('libusb (header only)', 'LGPL-2.1-or-later', 'https://github.com/libusb/libusb', holders(TP / 'libusb-1.0'), 'The text of the licence is in this list.')
part('libzip', 'BSD-3-Clause', 'https://libzip.org', read(TP / 'libzip/LICENSE'))
part('Mbed TLS', 'Apache-2.0 OR GPL-2.0-or-later', 'https://github.com/Mbed-TLS/mbedtls', 'Copyright The Mbed TLS Contributors', read(TP / 'mbedtls/LICENSE'))
part('libslirp', 'BSD-3-Clause and MIT', 'https://gitlab.freedesktop.org/slirp/libslirp', read(ATP / 'libslirp/COPYRIGHT'),
     'Parts of it come with these notices:', notices_in(ATP / 'libslirp'))
part('LZFSE', 'BSD-3-Clause', 'https://github.com/lzfse/lzfse', read(ATP / 'lzfse/LICENSE'))
part('libadrenotools', 'BSD-2-Clause', 'https://github.com/bylaws/libadrenotools', read(ATP / 'libadrenotools/LICENSE'))
part('linkernsbypass (changed)', 'BSD-2-Clause', 'https://github.com/bylaws/liblinkernsbypass', read(ATP / 'libadrenotools/lib/linkernsbypass/LICENSE'))

meta = json.loads(subprocess.run(['cargo', 'metadata', '--offline', '--locked', '--format-version', '1', '--filter-platform', 'aarch64-linux-android'],
                                 cwd=ROOT, capture_output=True, check=True).stdout)
pkgs = {p['id']: p for p in meta['packages']}
nodes = {n['id']: n for n in meta['resolve']['nodes']}
todo, used = [next(i for i, p in pkgs.items() if p['name'] == 'hayate-pvg')], set()
while todo:  # what is linked in: not what only builds or tests it, nor macros
    i = todo.pop()
    if i in used:
        continue
    used.add(i)
    todo += [d['pkg'] for d in nodes[i]['deps'] if any(k['kind'] is None for k in d['dep_kinds'])]
for p in sorted((pkgs[i] for i in used), key=lambda p: p['name']):
    if not p['source'] or 'crates.io' not in p['source'] or any('proc-macro' in t['kind'] for t in p['targets']):
        continue
    d = pathlib.Path(p['manifest_path']).parent
    f = next((d / n for n in ('LICENSE-MIT', 'LICENSE') if (d / n).exists()), None)
    if f is None:
        sys.exit(f'{p["name"]}: no licence text in {d}')
    who = ', '.join(re.sub(r'\s*<.*?>', '', a) for a in p['authors'])
    part(f'{p["name"]} {p["version"]} (Rust)', 'MIT' if f.name == 'LICENSE-MIT' else p['license'], p['repository'] or 'https://crates.io/crates/' + p['name'],
         'Copyright' not in read(f) and who and 'By ' + who, read(f))
part("Rust's standard library", 'MIT OR Apache-2.0', 'https://www.rust-lang.org',
     'Copyright (c) The Rust Project Contributors', read(next(pathlib.Path(p['manifest_path']).parent for p in pkgs.values() if p['name'] == 'libc') / 'LICENSE-APACHE'))
part('LLVM libc++ and compiler-rt', 'Apache-2.0 WITH LLVM-exception', 'https://llvm.org',
     'Copyright the LLVM Project contributors. Linked in by the Android NDK\'s compiler; its exception allows that without further notice. '
     'The text of the Apache License 2.0 is under Rust\'s standard library.')
part('GNU General Public License, version 3', 'text', 'https://www.gnu.org/licenses/gpl-3.0.html', read(ROOT / 'LICENSE'))
part('GNU General Public License, version 2', 'text', 'https://www.gnu.org/licenses/old-licenses/gpl-2.0.html', read(TP / 'usbmuxd/COPYING.GPLv2'))
part('GNU Lesser General Public License, version 3', 'text', 'https://www.gnu.org/licenses/lgpl-3.0.html', read(TP / 'idevicerestore/COPYING'))
part('GNU Lesser General Public License, version 2.1', 'text', 'https://www.gnu.org/licenses/old-licenses/lgpl-2.1.html', read(TP / 'libplist/COPYING.LESSER'))

out = ROOT / 'android/res/raw/licenses.txt'
out.write_bytes(('\n'.join(parts) + '\n').encode('utf-8'))
print(f'{out}: {len(parts)} parts, {out.stat().st_size // 1024} KB')
