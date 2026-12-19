"""Generate offline Mandarin initials using macOS's built-in ICU transliterator.

No network or Python packages are required. The generated data ships with the app;
Android does not need CoreFoundation. Re-run on macOS only when updating the data.
"""
import ctypes
import hashlib
import json
import platform
import unicodedata
from pathlib import Path

root = Path(__file__).resolve().parents[1]
cf = ctypes.CDLL('/System/Library/Frameworks/CoreFoundation.framework/CoreFoundation')
cf.CFStringCreateMutable.argtypes = [ctypes.c_void_p, ctypes.c_long]
cf.CFStringCreateMutable.restype = ctypes.c_void_p
cf.CFStringAppendCString.argtypes = [ctypes.c_void_p, ctypes.c_char_p, ctypes.c_uint32]
cf.CFStringTransform.argtypes = [ctypes.c_void_p, ctypes.c_void_p, ctypes.c_void_p, ctypes.c_bool]
cf.CFStringGetCString.argtypes = [ctypes.c_void_p, ctypes.c_void_p, ctypes.c_long, ctypes.c_uint32]
cf.CFRelease.argtypes = [ctypes.c_void_p]
transform = ctypes.c_void_p.in_dll(cf, 'kCFStringTransformMandarinLatin')
encoding = 0x08000100
groups = {}
count = 0
# Accept common alternative initials without generating exponential combinations.
alternatives = {
    '重': 'CZ', '長': 'CZ', '长': 'CZ', '樂': 'LY', '乐': 'LY',
    '行': 'HX', '降': 'JX', '藏': 'CZ', '調': 'DT', '调': 'DT',
    '單': 'CDS', '单': 'CDS', '朝': 'CZ', '傳': 'CZ', '传': 'CZ',
    '解': 'JX', '曾': 'CZ', '查': 'CZ', '柏': 'B', '薄': 'B',
}
for start, end in [(0x3400, 0x4DC0), (0x4E00, 0xA000), (0xF900, 0xFB00), (0x3007, 0x3008)]:
    for code in range(start, end):
        char = chr(code)
        value = cf.CFStringCreateMutable(None, 0)
        try:
            cf.CFStringAppendCString(value, char.encode('utf-8'), encoding)
            cf.CFStringTransform(value, None, transform, False)
            buffer = ctypes.create_string_buffer(256)
            if not cf.CFStringGetCString(value, buffer, len(buffer), encoding):
                continue
            latin = unicodedata.normalize('NFD', buffer.value.decode('utf-8')).upper()
            if not latin or not 'A' <= latin[0] <= 'Z':
                continue
            initials = alternatives.get(char, latin[0])
            groups[initials] = groups.get(initials, '') + char
            count += 1
        finally:
            cf.CFRelease(value)
out = root / 'app/src/main/assets/pinyin-initials-data.js'
text = ('/* Generated offline Mandarin initials; see scripts/generate-pinyin-initials.py. */\n'
        '(function(root,factory){if(typeof module===\'object\'&&module.exports)module.exports=factory();'
        'else root.ArcadePinyinData=factory();}(this,function(){return '
        + json.dumps(groups, ensure_ascii=False, separators=(',', ':')) + ';}));\n')
out.write_text(text)
receipt = {'generator': 'macOS CoreFoundation Mandarin-Latin (ICU)',
           'macOS': platform.mac_ver()[0], 'characters': count,
           'ranges': ['3400-4DBF', '4E00-9FFF', 'F900-FAFF', '3007'],
           'sha256': hashlib.sha256(out.read_bytes()).hexdigest(),
           'bytes': out.stat().st_size, 'alternativeInitials': alternatives}
(root / 'pinyin-data-origin.json').write_text(json.dumps(receipt, ensure_ascii=False, indent=2) + '\n')
print(json.dumps({k: receipt[k] for k in ['characters', 'bytes', 'sha256']}))
