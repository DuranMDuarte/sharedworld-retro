#!/usr/bin/env python3
"""Mechanical Java 17+ -> Java 8 rewrites for the SharedWorld 1.12.2 port.

Usage: downlevel.py <root-dir>
Everything here is a textual rewrite; `javac --release 8` is the oracle for what is left.
"""
import os
import re
import sys

IDENT = re.compile(r'[A-Za-z0-9_$]')


def receiver_start(src, dot):
    """Index where the receiver expression ending right before src[dot] ('.') begins."""
    i = dot - 1
    while i >= 0:
        c = src[i]
        if c in ')]':
            close, open_ = (')', '(') if c == ')' else (']', '[')
            depth = 0
            while i >= 0:
                if src[i] == close:
                    depth += 1
                elif src[i] == open_:
                    depth -= 1
                    if depth == 0:
                        break
                i -= 1
            i -= 1
            continue
        if IDENT.match(c) or c == '.':
            i -= 1
            continue
        if c == '>':  # generic call like Foo.<T>bar()
            j = i
            depth = 0
            while j >= 0:
                if src[j] == '>':
                    depth += 1
                elif src[j] == '<':
                    depth -= 1
                    if depth == 0:
                        break
                j -= 1
            if j > 0 and src[j - 1] == '.':
                i = j - 2
                continue
            break
        if c == ' ' and src[max(0, i - 3):i] == 'new':
            i -= 4
            continue
        break
    return i + 1


def args_end(src, open_idx):
    depth = 0
    j = open_idx
    n = len(src)
    while j < n:
        c = src[j]
        if c == '"':
            j += 1
            while src[j] != '"':
                if src[j] == '\\':
                    j += 1
                j += 1
        elif c == "'":
            j += 1
            while src[j] != "'":
                if src[j] == '\\':
                    j += 1
                j += 1
        elif c == '(':
            depth += 1
        elif c == ')':
            depth -= 1
            if depth == 0:
                return j
        j += 1
    raise ValueError('unbalanced')


def rewrite_postfix(src, method, builder, zero_args=None):
    """Rewrite recv.method(args) via builder(recv, args) -> new text."""
    pat = re.compile(r'\.%s\(' % re.escape(method))
    pos = 0
    while True:
        m = pat.search(src, pos)
        if not m:
            return src
        dot = m.start()
        open_idx = m.end() - 1
        end = args_end(src, open_idx)
        args = src[open_idx + 1:end].strip()
        if zero_args is True and args:
            pos = m.end()
            continue
        if zero_args is False and not args:
            pos = m.end()
            continue
        start = receiver_start(src, dot)
        recv = src[start:dot]
        if not recv.strip():
            pos = m.end()
            continue
        # skip static-looking receivers for readAllBytes etc. (e.g. Files.readAllBytes(p)) handled by args check
        new = builder(recv, args)
        src = src[:start] + new + src[end + 1:]
        pos = start + len(new)


def ensure_import(src, fqcn):
    if ('import %s;' % fqcn) in src:
        return src
    m = re.search(r'^package [^;]+;\s*\n', src, re.M)
    if not m:
        return src
    return src[:m.end()] + '\nimport %s;' % fqcn + src[m.end():]


def process(path):
    with open(path, encoding='utf-8') as f:
        src = f.read()
    orig = src
    if path.endswith('util/J8.java'):
        return False

    # logging
    src = src.replace('import org.slf4j.LoggerFactory;', 'import org.apache.logging.log4j.LogManager;')
    src = src.replace('import org.slf4j.Logger;', 'import org.apache.logging.log4j.Logger;')
    src = src.replace('org.slf4j.LoggerFactory.getLogger(', 'org.apache.logging.log4j.LogManager.getLogger(')
    src = src.replace('org.slf4j.Logger', 'org.apache.logging.log4j.Logger')
    src = src.replace('LoggerFactory.getLogger(', 'LogManager.getLogger(')

    uses_j8 = False

    def sub_static(a, b):
        nonlocal src, uses_j8
        pattern = re.compile(r'(?<![\w.])' + re.escape(a))
        if pattern.search(src):
            src = pattern.sub(b, src)
            uses_j8 = True

    sub_static('List.of(', 'J8.listOf(')
    sub_static('Set.of(', 'J8.setOf(')
    sub_static('Map.of(', 'J8.mapOf(')
    sub_static('List.copyOf(', 'J8.listCopyOf(')
    sub_static('Map.copyOf(', 'J8.mapCopyOf(')
    sub_static('Files.readString(', 'J8.readString(')
    sub_static('Files.writeString(', 'J8.writeString(')
    src = re.sub(r'(?<![\w.])Path\.of\(', 'java.nio.file.Paths.get(', src)
    src = src.replace('java.nio.file.Files.readString(', 'link.sharedworld.util.J8.readString(')
    src = src.replace('java.nio.file.Files.writeString(', 'link.sharedworld.util.J8.writeString(')

    before = src
    src = rewrite_postfix(src, 'isBlank', lambda r, a: 'J8.isBlank(%s)' % r, zero_args=True)
    src = rewrite_postfix(src, 'readNBytes', lambda r, a: 'J8.readNBytes(%s, %s)' % (r, a))
    src = rewrite_postfix(src, 'readAllBytes', lambda r, a: 'J8.readAllBytes(%s)' % r, zero_args=True)
    src = rewrite_postfix(src, 'transferTo', lambda r, a: 'J8.transferTo(%s, %s)' % (r, a))
    src = rewrite_postfix(src, 'toList', lambda r, a: '%s.collect(java.util.stream.Collectors.toList())' % r, zero_args=True)
    if src != before:
        uses_j8 = True

    if uses_j8 and 'package link.sharedworld.util;' not in src:
        src = ensure_import(src, 'link.sharedworld.util.J8')

    if src != orig:
        with open(path, 'w', encoding='utf-8') as f:
            f.write(src)
        return True
    return False


def main():
    root = sys.argv[1]
    changed = 0
    for dp, dn, fn in os.walk(root):
        for f in fn:
            if f.endswith('.java'):
                if process(os.path.join(dp, f)):
                    changed += 1
    print('files rewritten:', changed)


if __name__ == '__main__':
    main()
