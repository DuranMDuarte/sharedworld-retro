#!/usr/bin/env python3
"""Convert Java records into plain Java 8 classes (accessor methods keep the record names).

Usage: records_to_classes.py <root-dir>

Handles: nested records, generics, implements clauses, compact canonical constructors,
extra (delegating) constructors, annotations on components, varargs-free component lists.
The output keeps `name()` accessors so call sites do not change.
"""
import os
import re
import sys

REC_RE = re.compile(
    r'(?P<indent>^[ \t]*)(?P<mods>(?:(?:public|private|protected|static|final|abstract)\s+)*)'
    r'record\s+(?P<name>[A-Za-z_][A-Za-z0-9_]*)\s*(?P<tparams><[^>(]*(?:<[^>]*>[^>(]*)*>)?\s*\(',
    re.M,
)


def match_paren(src, i, open_c='(', close_c=')'):
    """src[i] == open_c; return index of matching close, skipping strings/comments."""
    depth = 0
    n = len(src)
    j = i
    while j < n:
        c = src[j]
        if c == '"':
            j += 1
            while j < n and src[j] != '"':
                if src[j] == '\\':
                    j += 1
                j += 1
        elif c == "'":
            j += 1
            while j < n and src[j] != "'":
                if src[j] == '\\':
                    j += 1
                j += 1
        elif src.startswith('//', j):
            while j < n and src[j] != '\n':
                j += 1
        elif src.startswith('/*', j):
            j = src.index('*/', j) + 1
        elif c == open_c:
            depth += 1
        elif c == close_c:
            depth -= 1
            if depth == 0:
                return j
        j += 1
    raise ValueError('unbalanced')


def split_top(s, sep=','):
    parts, depth, cur = [], 0, []
    for ch in s:
        if ch in '<([{':
            depth += 1
        elif ch in '>)]}':
            depth -= 1
        if ch == sep and depth == 0:
            parts.append(''.join(cur))
            cur = []
        else:
            cur.append(ch)
    tail = ''.join(cur)
    if tail.strip():
        parts.append(tail)
    return parts


def strip_comments(s):
    s = re.sub(r'/\*.*?\*/', '', s, flags=re.S)
    s = re.sub(r'//[^\n]*', '', s)
    return s


def parse_components(raw):
    comps = []
    for part in split_top(strip_comments(raw)):
        part = part.strip()
        if not part:
            continue
        part = re.sub(r'@\w+(\([^)]*\))?\s*', '', part)  # drop annotations
        m = re.match(r'(.*\S)\s+([A-Za-z_][A-Za-z0-9_]*)$', part, re.S)
        if not m:
            raise ValueError('cannot parse component: %r' % part)
        typ = ' '.join(m.group(1).split())
        comps.append((typ, m.group(2)))
    return comps


PRIMS = {'int', 'long', 'short', 'byte', 'char', 'boolean', 'float', 'double'}


def eq_expr(typ, name):
    if typ == 'double':
        return 'Double.compare(this.%s, other.%s) == 0' % (name, name)
    if typ == 'float':
        return 'Float.compare(this.%s, other.%s) == 0' % (name, name)
    if typ in PRIMS:
        return 'this.%s == other.%s' % (name, name)
    return 'java.util.Objects.equals(this.%s, other.%s)' % (name, name)


def convert_one(src, m):
    start = m.start()
    indent = m.group('indent')
    mods = m.group('mods') or ''
    name = m.group('name')
    tparams = m.group('tparams') or ''
    open_idx = m.end() - 1
    close_idx = match_paren(src, open_idx)
    comps = parse_components(src[open_idx + 1:close_idx])
    # after the closing paren: optional implements, then '{'
    k = close_idx + 1
    brace = src.index('{', k)
    implements = src[k:brace].strip()
    body_end = match_paren(src, brace, '{', '}')
    body = src[brace + 1:body_end]

    top_level = indent == '' and not mods.strip().startswith('static')
    is_nested = indent != ''
    mods_list = mods.split()
    if is_nested and 'static' not in mods_list:
        mods_list.append('static')
    if 'final' not in mods_list:
        mods_list.append('final')
    # order: visibility, static, final
    vis = [x for x in mods_list if x in ('public', 'private', 'protected')]
    rest = [x for x in mods_list if x not in vis]
    rest.sort(key=lambda x: {'static': 0, 'final': 1}.get(x, 2))
    head = ' '.join(vis + rest)

    ind = indent + '    '
    ind2 = ind + '    '
    out = []
    out.append('%s%s class %s%s%s {' % (indent, head, name, tparams, (' ' + implements) if implements else ''))
    for typ, nm in comps:
        out.append('%sprivate final %s %s;' % (ind, typ, nm))
    out.append('')

    # constructors in the body
    ncomp = len(comps)
    compact_re = re.compile(r'(^[ \t]*)((?:public|private|protected)\s+)?%s\s*\{' % re.escape(name), re.M)
    canon_re = re.compile(r'(^[ \t]*)((?:public|private|protected)\s+)?%s\s*\(' % re.escape(name), re.M)

    has_canonical = False
    new_body = body
    cm = compact_re.search(new_body)
    if cm:
        # compact canonical constructor
        bstart = new_body.index('{', cm.start())
        bend = match_paren(new_body, bstart, '{', '}')
        inner = new_body[bstart + 1:bend]
        params = ', '.join('%s %s' % (t, n) for t, n in comps)
        assigns = ''.join('\n%sthis.%s = %s;' % (ind2, n, n) for t, n in comps)
        ctor = '%s%sconstructor_placeholder' % (cm.group(1), cm.group(2) or 'public ')
        vis_c = (cm.group(2) or 'public ')
        repl = '%s%s%s(%s) {%s%s\n%s}' % (cm.group(1), vis_c, name, params, inner.rstrip('\n'), assigns, cm.group(1))
        new_body = new_body[:cm.start()] + repl + new_body[bend + 1:]
        has_canonical = True
    else:
        for cm2 in canon_re.finditer(new_body):
            p_open = new_body.index('(', cm2.start())
            p_close = match_paren(new_body, p_open)
            ps = split_top(strip_comments(new_body[p_open + 1:p_close]))
            if len([p for p in ps if p.strip()]) == ncomp:
                # require next non-space char after ')' to be '{' (a constructor, not a call)
                after = new_body[p_close + 1:].lstrip()
                if after.startswith('{') and 'this(' not in after[:after.index('}') if '}' in after else 0]:
                    has_canonical = True
                    break
    if not has_canonical:
        params = ', '.join('%s %s' % (t, n) for t, n in comps)
        out.append('%spublic %s(%s) {' % (ind, name, params))
        for t, n in comps:
            out.append('%sthis.%s = %s;' % (ind2, n, n))
        out.append('%s}' % ind)
        out.append('')

    # accessors (unless the body defines one)
    for typ, nm in comps:
        if re.search(r'\b%s\s*\(\s*\)\s*\{' % re.escape(nm), new_body):
            continue
        out.append('%spublic %s %s() {' % (ind, typ, nm))
        out.append('%sreturn this.%s;' % (ind2, nm))
        out.append('%s}' % ind)
        out.append('')

    # equals / hashCode / toString unless user-defined
    if not re.search(r'\bboolean\s+equals\s*\(', new_body):
        out.append('%s@Override' % ind)
        out.append('%spublic boolean equals(Object o) {' % ind)
        out.append('%sif (this == o) {' % ind2)
        out.append('%s    return true;' % ind2)
        out.append('%s}' % ind2)
        out.append('%sif (o == null || getClass() != o.getClass()) {' % ind2)
        out.append('%s    return false;' % ind2)
        out.append('%s}' % ind2)
        out.append('%s%s%s other = (%s%s) o;' % (ind2, name, '<?>' if False else '', name, ''))
        cond = ' && '.join(eq_expr(t, n) for t, n in comps) or 'true'
        out.append('%sreturn %s;' % (ind2, cond))
        out.append('%s}' % ind)
        out.append('')
    if not re.search(r'\bint\s+hashCode\s*\(', new_body):
        out.append('%s@Override' % ind)
        out.append('%spublic int hashCode() {' % ind)
        if comps:
            out.append('%sreturn java.util.Objects.hash(%s);' % (ind2, ', '.join('this.' + n for t, n in comps)))
        else:
            out.append('%sreturn 0;' % ind2)
        out.append('%s}' % ind)
        out.append('')
    if not re.search(r'\bString\s+toString\s*\(', new_body):
        out.append('%s@Override' % ind)
        out.append('%spublic String toString() {' % ind)
        parts = ' + ", " + '.join('"%s=" + this.%s' % (n, n) for t, n in comps)
        out.append('%sreturn "%s[" + %s + "]";' % (ind2, name, parts if parts else '""'))
        out.append('%s}' % ind)
        out.append('')

    out.append(new_body.strip('\n'))
    out.append('%s}' % indent)
    replacement = '\n'.join(out)
    return src[:start] + replacement + src[body_end + 1:]


def convert_file(path):
    with open(path, encoding='utf-8') as f:
        src = f.read()
    changed = False
    guard = 0
    while True:
        # skip matches that are inside comments/strings: a cheap heuristic on the line start
        m = None
        for cand in REC_RE.finditer(src):
            line_start = src.rfind('\n', 0, cand.start()) + 1
            prefix = src[line_start:cand.start()]
            if prefix.strip():
                continue
            if cand.group('indent').lstrip().startswith(('*', '/')):
                continue
            m = cand
            break
        if m is None:
            break
        src = convert_one(src, m)
        changed = True
        guard += 1
        if guard > 200:
            raise RuntimeError('too many iterations in ' + path)
    if changed:
        with open(path, 'w', encoding='utf-8') as f:
            f.write(src)
    return changed


def main():
    root = sys.argv[1]
    n = 0
    for dp, dn, fn in os.walk(root):
        for f in fn:
            if f.endswith('.java'):
                p = os.path.join(dp, f)
                try:
                    if convert_file(p):
                        n += 1
                        print('converted', p)
                except Exception as e:  # noqa
                    print('FAILED', p, e)
    print('files changed:', n)


if __name__ == '__main__':
    main()
