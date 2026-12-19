from pathlib import Path
import ctypes,json,re,unicodedata
root=Path(__file__).resolve().parents[2]
s=(root/'工程/app/src/main/assets/catalog.js').read_text();games=json.loads(s.split('=',1)[1].strip().rstrip(';'))
cf=ctypes.CDLL('/System/Library/Frameworks/CoreFoundation.framework/CoreFoundation')
cf.CFStringCreateMutable.argtypes=[ctypes.c_void_p,ctypes.c_long];cf.CFStringCreateMutable.restype=ctypes.c_void_p
cf.CFStringAppendCString.argtypes=[ctypes.c_void_p,ctypes.c_char_p,ctypes.c_uint32];cf.CFStringTransform.argtypes=[ctypes.c_void_p,ctypes.c_void_p,ctypes.c_void_p,ctypes.c_bool]
cf.CFStringGetCString.argtypes=[ctypes.c_void_p,ctypes.c_void_p,ctypes.c_long,ctypes.c_uint32];cf.CFRelease.argtypes=[ctypes.c_void_p]
transform=ctypes.c_void_p.in_dll(cf,'kCFStringTransformMandarinLatin')
def run_initials(text):
 p=cf.CFStringCreateMutable(None,0)
 try:
  cf.CFStringAppendCString(p,text.encode(),0x08000100);cf.CFStringTransform(p,None,transform,False)
  b=ctypes.create_string_buffer(4096);assert cf.CFStringGetCString(p,b,len(b),0x08000100)
  raw=unicodedata.normalize('NFD',b.value.decode()).upper()
  raw=''.join(ch for ch in raw if not unicodedata.combining(ch))
  syllables=re.findall('[A-Z]+',raw)
  assert len(syllables)==len(text),(text,syllables)
  return ''.join(word[0] for word in syllables)
 finally:cf.CFRelease(p)
def initials(text,roman=False):
 if roman:
  for a,b in [('Ⅳ','4'),('Ⅲ','3'),('Ⅱ','2'),('Ⅰ','1')]:text=text.replace(a,b)
 out=[]
 for part in re.findall('[\u3400-\u4dbf\u4e00-\u9fff]+|[A-Za-z0-9]+',text):
  out.append(run_initials(part) if re.search('[\u3400-\u4dbf\u4e00-\u9fff]',part) else part.upper())
 return ''.join(out)
rows=[]
for g in games:
 title=g['title'];full=initials(title)
 stem=re.match('[\u3400-\u4dbf\u4e00-\u9fff]+',title)
 base=run_initials(stem[0]) if stem else full
 rows.append({'id':g['id'],'title':title,'initials':full,'baseInitials':base,'romanArabicInitials':initials(title,True),'numericTokens':re.findall(r'\d+',title)})
(root/'电脑测试证据/搜索逐款核验/independent-queries.json').write_text(json.dumps({'method':'macOS whole-phrase Mandarin-Latin conversion; does not read runtime initials dictionary; punctuation omitted; Roman-number variants tested separately','rows':rows},ensure_ascii=False,indent=2)+'\n')
print('Independent expected search queries:',len(rows))
