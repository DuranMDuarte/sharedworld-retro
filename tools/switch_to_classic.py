#!/usr/bin/env python3
"""Convert arrow-style `switch` (statements and `return switch` expressions) to classic switches.

Usage: switch_to_classic.py <file.java>...   (rewrites in place; prints what it could not handle)
"""
import re
import sys


def skip_literal(src, j):
    c = src[j]
    n = len(src)
    if c == '"':
        j += 1
        while j < n and src[j] != '"':
            if src[j] == '\\':
                j += 1
            j += 1
        return j + 1
    if c == "'":
        j += 1
        while j < n and src[j] != "'":
            if src[j] == '\\':
                j += 1
            j += 1
        return j + 1
    if src.startswith('//', j):
        while j < n and src[j] != '\n':
            j += 1
        return j
    if src.startswith('/*', j):
        return src.index('*/', j) + 2
    return j


def find_close(src, i, open_c, close_c):
    depth = 0
    j = i
    n = len(src)
    while j < n:
        c = src[j]
        if c in '"\'' or src.startswith('//', j) or src.startswith('/*', j):
            j = skip_literal(src, j)
            continue
        if c == open_c:
            depth += 1
        elif c == close_c:
            depth -= 1
            if depth == 0:
                return j
        j += 1
    raise ValueError('unbalanced %s' % open_c)


def scan_to(src, j, stops):
    """Advance from j to first char in `stops` at nesting depth 0 ((), {}, [])."""
    depth = 0
    n = len(src)
    while j < n:
        c = src[j]
        if c in '"\'' or src.startswith('//', j) or src.startswith('/*', j):
            j = skip_literal(src, j)
            continue
        if c in '({[':
            depth += 1
        elif c in ')}]':
            if depth == 0 and c in stops:
                return j
            depth -= 1
        elif depth == 0 and c in stops:
            return j
        j += 1
    raise ValueError('stop not found')



def last_stmt_terminal(inner):
    """True when the last top-level statement of a block body is return/throw/continue/break."""
    depth = 0
    last_boundary = 0
    j = 0
    n = len(inner)
    while j < n:
        c = inner[j]
        if c in '"\'' or inner.startswith('//', j) or inner.startswith('/*', j):
            j = skip_literal(inner, j)
            continue
        if c in '({[':
            depth += 1
        elif c in ')]':
            depth -= 1
        elif c == '}':
            depth -= 1
            if depth == 0:
                last_boundary = j + 1
        elif c == ';' and depth == 0:
            last_boundary = j + 1
        j += 1
    tail = inner[last_boundary:].strip()
    if not tail:
        # block ended on a boundary: find the final statement before it
        stripped = inner.rstrip()
        # walk back to the previous boundary
        depth = 0
        k = len(stripped) - 1
        end = len(stripped)
        # last statement ends at `end`; find its start by scanning boundaries again excluding the final one
        b2 = 0
        depth = 0
        j = 0
        bounds = []
        while j < len(stripped):
            c = stripped[j]
            if c in '"\'' or stripped.startswith('//', j) or stripped.startswith('/*', j):
                j = skip_literal(stripped, j)
                continue
            if c in '({[':
                depth += 1
            elif c in ')]':
                depth -= 1
            elif c == '}':
                depth -= 1
                if depth == 0:
                    bounds.append(j + 1)
            elif c == ';' and depth == 0:
                bounds.append(j + 1)
            j += 1
        prev = bounds[-2] if len(bounds) >= 2 else 0
        tail = stripped[prev:].strip()
    return bool(re.match(r'(return|throw|continue|break)\b', tail))



def base_indent_of(src, line_start):
    return re.match(r'[ \t]*', src[line_start:]).group(0)


SWITCH_RE = re.compile(r'\bswitch\s*\(')


def transform_switch(src, sw_start, is_return, ret_start, assign_lhs=None, decl_type=None, stmt_start=None):
    """sw_start: index of `switch`. Returns (new_src, consumed_end_delta) or None if not arrow form."""
    p_open = src.index('(', sw_start)
    p_close = find_close(src, p_open, '(', ')')
    b_open = src.index('{', p_close)
    b_close = find_close(src, b_open, '{', '}')
    body = src[b_open + 1:b_close]
    if '->' not in body:
        return None
    indent_m = re.search(r'([ \t]*)$', src[:sw_start if not is_return else ret_start][src.rfind('\n', 0, sw_start) + 1:])
    base_indent = re.match(r'[ \t]*', src[src.rfind('\n', 0, sw_start if not is_return else ret_start) + 1:]).group(0)
    if assign_lhs is not None:
        base_indent = re.match(r'[ \t]*', src[src.rfind('\n', 0, stmt_start) + 1:]).group(0)
    ind = base_indent + '    '

    # parse cases
    out_cases = []
    j = 0
    has_default = False
    n = len(body)
    while j < n:
        while j < n and body[j].isspace():
            j += 1
        if j >= n:
            break
        if body.startswith('//', j):
            e = body.find('\n', j)
            e = n if e < 0 else e
            out_cases.append(([], body[j:e], 'comment', True))
            j = e
            continue
        if body.startswith('/*', j):
            e = body.index('*/', j) + 2
            out_cases.append(([], body[j:e], 'comment', True))
            j = e
            continue
        if body.startswith('case ', j) or body.startswith('default', j):
            arrow = scan_to(body, j, '-')
            # find "->" at depth 0
            k = j
            while True:
                k = scan_to(body, k, '-')
                if body.startswith('->', k):
                    arrow = k
                    break
                k += 1
            label = body[j:arrow].strip()
            if label.startswith('default'):
                has_default = True
                labels = ['default:']
            else:
                items = [x.strip() for x in label[len('case'):].strip().split(',')]
                labels = ['case %s:' % it for it in items]
            k = arrow + 2
            while body[k].isspace():
                k += 1
            if body[k] == '{':
                e = find_close(body, k, '{', '}')
                block = body[k:e + 1]
                terminal = last_stmt_terminal(body[k + 1:e])
                stmt = block
                if is_return:
                    stmt = re.sub(r'\byield\s+', 'return ', stmt)
                    terminal = True
                elif assign_lhs is not None:
                    stmt = re.sub(r'\byield\s+([^;]+);', lambda mm: '%s = %s; break;' % (assign_lhs, mm.group(1)), stmt)
                    terminal = True
                j = e + 1
                out_cases.append((labels, stmt, 'block', terminal))
            else:
                e = scan_to(body, k, ';')
                expr = body[k:e].strip()
                j = e + 1
                if expr.startswith('throw '):
                    out_cases.append((labels, expr + ';', 'throw', True))
                elif is_return:
                    out_cases.append((labels, 'return %s;' % expr, 'expr', True))
                elif assign_lhs is not None:
                    out_cases.append((labels, '%s = %s;' % (assign_lhs, expr), 'expr', False))
                else:
                    out_cases.append((labels, expr + ';', 'expr', False))
        else:
            raise ValueError('unexpected token in switch body: %r' % body[j:j + 40])

    lines = []
    if assign_lhs is not None and decl_type:
        lines.append('%s %s;' % (decl_type, assign_lhs))
        lines.append('%s%s' % (base_indent, ''))
        lines[-1] = base_indent + src[sw_start:b_open + 1]
    else:
        head = src[sw_start:b_open + 1]
        lines.append(head)
    for labels, stmt, kind, terminal in out_cases:
        if kind == 'comment':
            lines.append('%s%s' % (ind, stmt))
            continue
        for lab in labels[:-1]:
            lines.append('%s%s' % (ind, lab))
        last = labels[-1]
        stmt_lines = stmt.split('\n')
        first = '%s%s %s' % (ind, last, stmt_lines[0])
        lines.append(first)
        for sl in stmt_lines[1:]:
            lines.append(sl)
        if not terminal:
            lines.append('%s    break;' % ind)
    lines.append('%s}' % base_indent)
    new = '\n'.join(lines)
    if assign_lhs is not None and not has_default:
        new = new[:-1] + '    default: throw new IllegalStateException("unreachable");\n' + base_indent + '}'
    if is_return and not has_default:
        new += '\n%sthrow new IllegalStateException("unreachable");' % base_indent
    # consume trailing ';' of return switch
    end = b_close + 1
    if is_return or assign_lhs is not None:
        end = src.index(';', b_close) + 1
    return new, end


def process(path):
    with open(path, encoding='utf-8') as f:
        src = f.read()
    changed = False
    pos = 0
    while True:
        m = SWITCH_RE.search(src, pos)
        if not m:
            break
        s = m.start()
        # skip literals/comments
        line_start = src.rfind('\n', 0, s) + 1
        prefix = src[line_start:s]
        if prefix.strip().startswith(('//', '*', '/*')):
            pos = m.end()
            continue
        is_return = False
        ret_start = s
        mm = re.search(r'\breturn\s+$', prefix)
        if mm:
            is_return = True
            ret_start = line_start + mm.start()
        elif re.match(r'^\s*(?:(?:final\s+)?([\w.<>\[\]?, ]+?)\s+)?([\w.\[\]]+)\s*=\s*$', prefix) and not re.match(r'^\s*(return|throw)\b', prefix):
            am = re.match(r'^\s*(?:(?:final\s+)?([\w.<>\[\]?, ]+?)\s+)?([\w.\[\]]+)\s*=\s*$', prefix)
            decl_type = am.group(1)
            lhs = am.group(2)
            stmt_start = line_start
            res = transform_switch(src, s, False, s, assign_lhs=lhs, decl_type=decl_type, stmt_start=stmt_start)
            if res is None:
                pos = m.end()
                continue
            new, end = res
            new = base_indent_of(src, line_start) + new
            src = src[:line_start] + new + src[end:]
            changed = True
            pos = line_start + 1
            continue
        elif prefix.strip() and not prefix.rstrip().endswith('{') and not re.search(r'(\belse|\)|:)\s*$', prefix):
            # switch used as an expression in some other context (assignment etc.) -> report
            try:
                p_open = src.index('(', s)
                p_close = find_close(src, p_open, '(', ')')
                b_open = src.index('{', p_close)
                b_close = find_close(src, b_open, '{', '}')
                if '->' in src[b_open:b_close]:
                    print('MANUAL (expression context): %s:%d' % (path, src.count('\n', 0, s) + 1))
            except ValueError:
                pass
            pos = m.end()
            continue
        res = transform_switch(src, s, is_return, ret_start)
        if res is None:
            pos = m.end()
            continue
        new, end = res
        start = ret_start if is_return else s
        if is_return:
            # keep the text between line_start and `return` (indentation)
            new = new  # switch text replaces `return switch...;`
        src = src[:start] + new + src[end:]
        changed = True
        pos = start + 1
    if changed:
        with open(path, 'w', encoding='utf-8') as f:
            f.write(src)
        print('rewrote', path)


if __name__ == '__main__':
    for p in sys.argv[1:]:
        try:
            process(p)
        except Exception as e:  # noqa
            print('FAILED', p, e)
