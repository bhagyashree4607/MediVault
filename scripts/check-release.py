"""Check tracked source or packaged ZIP for common credential and artifact mistakes.
Not an exhaustive secret scanner. Run from a clean checkout: python scripts/check-release.py
or python scripts/check-release.py path/to/MedChain-QA-Release-Candidate.zip
"""
import json, pathlib, re, subprocess, sys, zipfile
root=pathlib.Path(__file__).resolve().parent.parent
def sources():
    if len(sys.argv)>1:
        with zipfile.ZipFile(sys.argv[1]) as z:
            assert z.testzip() is None, "Corrupt ZIP"
            for n in z.namelist():
                if n.endswith('/') or not n.startswith('medchain/'):continue
                yield n.removeprefix('medchain/'),z.read(n)
    else:
        names=subprocess.check_output(['git','ls-files','-z'],cwd=root).decode().split('\0')
        for name in filter(None,names):yield name,(root/name).read_bytes()
issues=[]; count=0
patterns=[r'-----BEGIN (?:RSA |EC |OPENSSH |DSA )?PRIVATE KEY-----',r'gh[pousr]_[A-Za-z0-9]{30,}',r'github_pat_[A-Za-z0-9_]{30,}',r'AKIA[A-Z0-9]{16}',r'AIza[A-Za-z0-9_-]{35}']
# Break patterns when checking the scanner itself; it contains pattern definitions only.
for name,raw in sources():
    count+=1
    path=pathlib.PurePosixPath(name);base=path.name
    if any(p in ('node_modules','target','dist','.git','coverage','test-results') for p in path.parts):issues.append((name,'generated or private directory'))
    if (base.startswith('.env') and base!='.env.example') or base.endswith(('.pem','.key','.p12','.jks','.sql.gz')):issues.append((name,'private configuration or key'))
    try:s=raw.decode('utf-8')
    except UnicodeDecodeError:continue
    if name!='scripts/check-release.py' and any(re.search(p,s) for p in patterns):issues.append((name,'credential-like token'))
    if base=='.env.example':
        for line in s.splitlines():
            if re.match(r'^[A-Z_]*(PASSWORD|SECRET|TOKEN|API_KEY)=.+$',line):issues.append((name,'nonempty sample secret'))
    if name.startswith('postman/') and base.endswith('.json'):
        try:
            for v in json.loads(s).get('variable',[]):
                if re.search(r'password|token|secret',v.get('key',''),re.I) and v.get('value'):issues.append((name,'nonempty collection secret'))
        except ValueError:issues.append((name,'invalid collection JSON'))
print(f"Checked {count} source files; {len(issues)} issue(s). This is a limited pattern and package-content check, not a security certification.")
for issue in issues:print(*issue,sep=': ')
sys.exit(bool(issues))
