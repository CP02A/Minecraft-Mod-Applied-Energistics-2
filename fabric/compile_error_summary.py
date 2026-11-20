"""Summarizes the Fabric compile errors for splitting the port work.

Usage: ./gradlew :fabric:compileJava > fabric/build/port-reports/compile-errors.txt 2>&1
       python -I fabric/compile_error_summary.py fabric/build/port-reports/compile-errors.txt fabric/build/port-reports/compile-errors-summary.md
"""
import re, sys, collections
log, out = sys.argv[1], sys.argv[2]
lines = open(log, encoding='utf-8', errors='replace').read().splitlines()
end = next((i for i, l in enumerate(lines) if l.startswith('* What went wrong')), len(lines))
lines = lines[:end]
SEP = '[' + chr(92) * 2 + '/]'
err_re = re.compile(r'^(.*?' + SEP + r'(ae2MainSources|ae2ClientSources|main' + SEP + r'java)' + SEP + r'(.*?\.java)):(\d+): error: (.*)$')
errors = []
i = 0
while i < len(lines):
    m = err_re.match(lines[i])
    if m:
        rel = m.group(3).replace(chr(92), '/')
        msg = m.group(5)
        ctx = []
        j = i + 1
        while j < len(lines) and not err_re.match(lines[j]) and j < i + 12:
            ctx.append(lines[j]); j += 1
        errors.append(dict(set=m.group(2), file=rel, line=int(m.group(4)), msg=msg, ctx=ctx))
        i = j
    else:
        i += 1

def pkg2(f):
    parts = f.split('/')[:-1]
    if parts[:2] == ['appeng', 'fabric']:
        return 'appeng.fabric (glue)'
    return '.'.join(parts[:3]) if len(parts) >= 3 else '.'.join(parts)

def category(e):
    msg = e['msg']; ctx = '\n'.join(e['ctx'])
    m = re.match(r'package (\S+) does not exist', msg)
    if m:
        p = m.group(1)
        # import of pkg.Class : find code line for class
        code = e['ctx'][0].strip() if e['ctx'] else ''
        cm = re.search(re.escape(p) + r'\.(\w+)', code)
        return ('missing package', p + ('.' + cm.group(1) if cm else ''))
    if msg.startswith('cannot find symbol'):
        sym = re.search(r'symbol:[ \t]+(class|method|variable|constructor|interface|enum|record|static)[ \t]+([^\n]*)', ctx)
        loc = re.search(r'location:[ \t]+([^\n]*)', ctx)
        if sym:
            kind, name = sym.group(1), sym.group(2).strip()
            l = loc.group(1).strip() if loc else ''
            if kind in ('class', 'interface', 'enum', 'record'):
                if l.startswith('package '):
                    return ('missing class', l[len('package '):] + '.' + name)
                return ('missing class', name)
            if kind == 'static':
                return ('missing member', f'{l}#{name}')
            lm = re.match(r'(?:variable \w+ of type|class|interface|enum|record|package)\s+(\S+)', l)
            owner = lm.group(1) if lm else (l or '?')
            owner = re.sub(r'<.*', '', owner)
            name = re.sub(r'\(.*', '()', name)
            if kind == 'variable':
                # an unresolved simple name: usually an inherited field/a class whose import failed
                return ('missing member', f'{owner}#{name} (variable)')
            return ('missing member', f'{owner}#{name}')
        return ('cannot find symbol', '?')
    m = re.match(r'(\S+) is not abstract and does not override abstract method (\S+?)\(', msg)
    if m:
        return ('abstract method not implemented', m.group(2) + '()')
    if 'cannot override' in msg or 'does not override' in msg or 'method does not override' in msg:
        return ('override mismatch', re.sub(r'\(.*?\)', '()', msg)[:120])
    if 'incompatible types' in msg:
        return ('incompatible types', msg[:120])
    return ('other', re.sub(r"'[^']*'|\b\w+\.\w[\w.$]*", '…', msg)[:100])

for e in errors:
    e['cat'] = category(e)
by_pkg = collections.Counter(pkg2(e['file']) for e in errors)
files_by_pkg = collections.defaultdict(set)
for e in errors: files_by_pkg[pkg2(e['file'])].add(e['file'])
by_cat = collections.Counter(e['cat'][0] for e in errors)
by_key = collections.Counter(e['cat'] for e in errors)

# missing shim/neoforge classes: missing packages/classes under appeng.shim / net.neoforged
def ns_group(key):
    return key
shim_missing = collections.Counter()
for (cat, key), n in by_key.items():
    if cat in ('missing package', 'missing class') and (key.startswith('appeng.shim') or key.startswith('net.neoforged')):
        shim_missing[key] += n
# Files that depend on code excluded from the Fabric compile (GuideME users, integrations) or on third-party mods:
# their errors are (mostly) cascades of the exclusions, not shim gaps
import os
GEN = os.path.join(os.path.dirname(os.path.abspath(log)), '..', 'generated')
EXCL_RE = re.compile(r'\b(AEBaseScreen|MEStorageScreen|PatternAccessTermScreen|PriorityScreen|AppEngClient|GuideItem)\b'
                     r'|appeng\.client\.guidebook|appeng\.integration\.|appeng\.client\.integrations|\bguideme\.'
                     r'|\bmezz\.jei|\bme\.shedaniel|\bdev\.emi|\bmcp\.mobius|\bsnownee\.jade|\btop\.theillusivec4')
# Classes that (transitively) extend an excluded class inherit its loss: propagate through "extends"
EXCLUDED_NAMES = {'AEBaseScreen', 'MEStorageScreen', 'PatternAccessTermScreen', 'PriorityScreen', 'AppEngClient', 'GuideItem'}
_texts = {}
for d in ('ae2MainSources', 'ae2ClientSources'):
    for root, _, files in os.walk(os.path.join(GEN, d)):
        for f in files:
            if f.endswith('.java'):
                _texts[f[:-5]] = open(os.path.join(root, f), encoding='utf-8').read()
_changed = True
while _changed:
    _changed = False
    for name, txt in _texts.items():
        if name in EXCLUDED_NAMES:
            continue
        for m in re.finditer(r'\bextends\s+([\w.]+)', txt):
            if m.group(1).split('.')[-1] in EXCLUDED_NAMES:
                EXCLUDED_NAMES.add(name)
                _changed = True
                break
EXCL_RE = re.compile(r'\b(' + '|'.join(sorted(EXCLUDED_NAMES - {'AppEngClient', 'GuideItem'})) + r')\b'
                     r'|appeng\.client\.guidebook|appeng\.integration\.|appeng\.client\.integrations|\bguideme\.'
                     r'|\bmezz\.jei|\bme\.shedaniel|\bdev\.emi|\bmcp\.mobius|\bsnownee\.jade|\btop\.theillusivec4')
print('excluded-dependent classes:', len(EXCLUDED_NAMES))
def blocked(rel, set_):
    d = {'ae2MainSources': 'ae2MainSources', 'ae2ClientSources': 'ae2ClientSources'}.get(set_)
    if not d:
        return False
    p = os.path.join(GEN, d, *rel.split('/'))
    try:
        txt = open(p, encoding='utf-8').read()
    except OSError:
        return False
    return bool(EXCL_RE.search(txt))
for e in errors:
    # AppEngClient/GuideItem are referenced from many otherwise unrelated files: only the errors mentioning them count
    e['blocked'] = (blocked(e['file'], e['set']) or e['file'].startswith('appeng/fabric/AE2ShimClientMod')
                    or bool(re.search(r'\b(AppEngClient|GuideItem)\b', e['msg'] + '\n' + '\n'.join(e['ctx'][:4]))))

own_key = collections.Counter(e['cat'] for e in errors if not e['blocked'])
own_cat = collections.Counter(e['cat'][0] for e in errors if not e['blocked'])
W = []
W.append('# Fabric compile errors summary\n')
W.append(f'Generated from `fabric/build/port-reports/compile-errors.txt` (`./gradlew :fabric:compileJava`, javac with '
         f'`-Xmaxerrs 100000 -XDshould-stop.ifError=ATTR`, so method bodies are attributed even after import errors; '
         f'expect cascades: one missing class causes an error at every use).\n')
W.append(f'**Total errors: {len(errors)}** in {len(set(e["file"] for e in errors))} files '
         f'(main sources: {sum(1 for e in errors if e["set"]=="ae2MainSources")}, client sources: '
         f'{sum(1 for e in errors if e["set"]=="ae2ClientSources")}, fabric glue: {sum(1 for e in errors if e["file"].startswith("appeng/fabric"))}).\n')
W.append('File paths are relative to `src/main/java` / `src/client/java` of the root project (copied to '
         '`fabric/build/generated/ae2{Main,Client}Sources`).\n')
nb = sum(1 for e in errors if e['blocked'])
W.append(f'**{nb} errors are in files that reference code excluded from the Fabric compile** (the GuideME users '
         f'`AEBaseScreen`, `MEStorageScreen`, `AppEngClient`..., `appeng.integration`, or third-party mod APIs). Most of '
         f'them are cascades (e.g. every screen extending the excluded `AEBaseScreen` loses all inherited members) and '
         f'go away when the exclusions are lifted; they are counted in the "excl." columns below. '
         f'**{len(errors) - nb} errors are in files without such references** ("own" columns): these are the real shim '
         f'gaps / API differences to work on now. (Heuristic: a file counts as "excl." if it mentions an excluded class, '
         f'a class that transitively extends one, `appeng.integration`, GuideME or a third-party mod package.)\n')
W.append('\n## Errors by AE2 package (top levels under appeng)\n\n| Package | Errors | own | excl. | Files |\n|---|---:|---:|---:|---:|')
for p, n in by_pkg.most_common():
    own = sum(1 for e in errors if pkg2(e['file']) == p and not e['blocked'])
    W.append(f'| {p} | {n} | {own} | {n - own} | {len(files_by_pkg[p])} |')
W.append('\n## Errors by kind\n\n| Kind | Errors | own |\n|---|---:|---:|')
for c, n in by_cat.most_common():
    W.append(f'| {c} | {n} | {own_cat[c]} |')
W.append('\n## Missing shim / NeoForge classes and packages\n\nReferences to NeoForge packages/classes that the shim does not provide '
         '(`net.neoforged.*` = no shim class in that package, so the reference was not rewritten; `appeng.shim.*` = rewritten, '
         'but the class/member is missing in the shim).\n\n| Missing | Errors |\n|---|---:|')
for k, n in shim_missing.most_common():
    W.append(f'| `{k}` | {n} |')
srt = lambda: sorted(by_key.items(), key=lambda kv: (-own_key[kv[0]], -kv[1], kv[0][1]))
W.append('\n## Missing packages / classes (all, incl. excluded AE2 code and third-party mods)\n\n| Kind | Symbol | Errors | own |\n|---|---|---:|---:|')
for (c, k), n in srt():
    if c in ('missing package', 'missing class'):
        W.append(f'| {c} | `{k}` | {n} | {own_key[(c, k)]} |')
W.append('\n## Missing members (methods/fields on existing types; "(variable)" = unresolved simple name)\n\nSorted by "own" count.\n\n| Owner#member | Errors | own |\n|---|---:|---:|')
for (c, k), n in srt():
    if c == 'missing member':
        W.append(f'| `{k}` | {n} | {own_key[(c, k)]} |')
W.append('\n## Other errors\n\n| Kind | Detail | Errors | own |\n|---|---|---:|---:|')
for (c, k), n in srt():
    if c not in ('missing package', 'missing class', 'missing member'):
        W.append(f'| {c} | {k.replace("|", "/")} | {n} | {own_key[(c, k)]} |')
W.append('\n## Files by error count (all files)\n\n| File | Errors | own |\n|---|---:|---:|')
own_file = collections.Counter(e['file'] for e in errors if not e['blocked'])
for f, n in collections.Counter(e['file'] for e in errors).most_common():
    W.append(f'| {f} | {n} | {own_file[f]} |')
open(out, 'w', encoding='utf-8').write('\n'.join(W) + '\n')
print(len(errors))
