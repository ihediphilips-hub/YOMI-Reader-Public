#!/usr/bin/env python3
"""Audit an official extension APK's library references against a built host APK.
Usage: python tests/plugin-runtime/apk_abi_audit.py extension.apk app.apk
Static DEX ABI check only; does not execute Android or extension code.
"""
import struct
import sys
import zipfile


def dex(data):
    def u32(offset): return struct.unpack_from('<I', data, offset)[0]
    def leb(offset):
        value = shift = 0
        while True:
            b = data[offset]; offset += 1
            value |= (b & 127) << shift
            if not b & 128: return value, offset
            shift += 7
    strings = []
    count, start = struct.unpack_from('<II', data, 56)
    for i in range(count):
        offset = u32(start + i * 4)
        _, offset = leb(offset)
        strings.append(data[offset:data.index(b'\0', offset)].decode('utf-8', errors='replace'))
    count, start = struct.unpack_from('<II', data, 64)
    types = [strings[u32(start + i * 4)] for i in range(count)]
    def type_list(offset):
        if not offset: return ()
        n = u32(offset)
        return tuple(types[struct.unpack_from('<H', data, offset + 4 + j * 2)[0]] for j in range(n))
    count, start = struct.unpack_from('<II', data, 72)
    prototypes = []
    for i in range(count):
        _, ret, params = struct.unpack_from('<III', data, start + i * 12)
        prototypes.append('(' + ''.join(type_list(params)) + ')' + types[ret])
    count, start = struct.unpack_from('<II', data, 88)
    methods = []
    for i in range(count):
        owner, proto, name = struct.unpack_from('<HHI', data, start + i * 8)
        methods.append((types[owner], strings[name], prototypes[proto]))
    count, start = struct.unpack_from('<II', data, 80)
    fields = []
    for i in range(count):
        owner, typ, name = struct.unpack_from('<HHI', data, start + i * 8)
        fields.append((types[owner], strings[name], types[typ]))
    classes = {}
    count, start = struct.unpack_from('<II', data, 96)
    for i in range(count):
        cls, class_flags, super_id, interfaces, _, _, class_data, _ = struct.unpack_from('<8I', data, start + 32 * i)
        owner = types[cls]
        parents = ((types[super_id],) if super_id != 0xffffffff else ()) + type_list(interfaces)
        declared_methods, declared_fields, method_flags = set(), set(), {}
        if class_data:
            counts = []
            for _ in range(4):
                value, class_data = leb(class_data); counts.append(value)
            for n in counts[:2]:
                idx = 0
                for _ in range(n):
                    delta, class_data = leb(class_data); idx += delta
                    _, class_data = leb(class_data)
                    declared_fields.add(fields[idx][1:])
            for n in counts[2:]:
                idx = 0
                for _ in range(n):
                    delta, class_data = leb(class_data); idx += delta
                    access, class_data = leb(class_data)
                    _, class_data = leb(class_data)
                    declared_methods.add(methods[idx][1:])
                    method_flags[methods[idx][1:]] = access
        classes[owner] = (parents, declared_methods, declared_fields, method_flags, class_flags)
    return types, methods, fields, classes


def apk(path):
    types, methods, fields, classes = set(), set(), set(), {}
    with zipfile.ZipFile(path) as z:
        for name in z.namelist():
            if name.startswith('classes') and name.endswith('.dex'):
                ts, ms, fs, cs = dex(z.read(name))
                types.update(ts); methods.update(ms); fields.update(fs); classes.update(cs)
    return types, methods, fields, classes


def audit(extension, host):
    ts, ms, fs, ec = apk(extension)
    _, _, _, hc = apk(host)
    classes = dict(hc); classes.update(ec)
    prefixes = ('Lkotlin/', 'Lkotlinx/', 'Lokhttp3/', 'Lokio/', 'Lorg/jsoup/',
                'Luy/', 'Leu/kanade/', 'Lcom/squareup/')
    def external(owner): return owner.startswith(prefixes) and owner not in ec
    def find(owner, signature, slot, seen=None):
        seen = set() if seen is None else seen
        if owner in seen or owner not in classes: return False
        seen.add(owner)
        parents, declared_methods, declared_fields = classes[owner][:3]
        declared = declared_methods if slot == 1 else declared_fields
        if signature in declared: return True
        # Constructors are never inherited.
        if slot == 1 and signature[0] == '<init>': return False
        return any(find(parent, signature, slot, seen) for parent in parents)
    missing = []
    for typ in sorted(ts):
        if external(typ) and typ not in classes: missing.append('TYPE ' + typ)
    checked = 0
    for slot, refs in ((1, ms), (2, fs)):
        for owner, name, signature in sorted(refs):
            if not external(owner): continue
            checked += 1
            # java.lang.Object members are supplied by Android, not defined in the APK.
            if slot == 1 and (name, signature) in {('getClass', '()Ljava/lang/Class;'), ('toString', '()Ljava/lang/String;'), ('hashCode', '()I'), ('equals', '(Ljava/lang/Object;)Z')}:
                continue
            if not find(owner, (name, signature), slot):
                missing.append(('METHOD ' if slot == 1 else 'FIELD ') + owner + ' ' + name + ' ' + signature)
    # Separately loaded extensions cannot inherit host-only D8 default rewrites.
    def concrete(owner, signature, seen=None):
        seen = set() if seen is None else seen
        if owner in seen or owner not in classes: return False
        seen.add(owner)
        parents, _, _, flags, _ = classes[owner]
        access = flags.get(signature)
        if access is not None and not access & (0x400 | 0x8): return True
        return any(concrete(parent, signature, seen) for parent in parents)
    def requirements(owner, seen=None):
        seen = set() if seen is None else seen
        if owner in seen or owner not in classes: return set()
        seen.add(owner)
        parents, _, _, flags, _ = classes[owner]
        required = {sig for sig, access in flags.items() if access & 0x400 and not access & 0x8}
        for parent in parents: required.update(requirements(parent, seen))
        return required
    inherited_checked = 0
    for owner, data in sorted(ec.items()):
        if data[4] & (0x400 | 0x200): continue
        for signature in sorted(requirements(owner)):
            inherited_checked += 1
            if not concrete(owner, signature):
                missing.append('INHERITED ' + owner + ' ' + ' '.join(signature))
    print('Static inherited abstract obligations checked:', inherited_checked)
    print('Static extension library ABI references checked:', checked)
    for item in missing: print(item)
    print('PASS' if not missing else 'FAIL', 'missing library symbols:', len(missing))
    return not missing

if __name__ == '__main__':
    if len(sys.argv) != 3:
        raise SystemExit(__doc__)
    raise SystemExit(0 if audit(sys.argv[1], sys.argv[2]) else 1)
