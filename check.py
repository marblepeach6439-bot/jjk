"""Static checks that need no Paper jar: config keys and the worst-case damage table."""
import re, glob, yaml
cfg = yaml.safe_load(open('src/main/resources/config.yml'))
src = ''.join(open(f).read() for f in glob.glob('src/main/java/**/*.java', recursive=True))
def has(path):
    node = cfg
    for part in path.split('.'):
        if not isinstance(node, dict) or part not in node: return False
        node = node[part]
    return True
bad = [p for p in re.findall(r'(?:num|integer|getIntegerList|getBoolean|getStringList)\("([a-z][\w.-]*[\w])"\)', src) if not has(p)]
bad += [f'{a}.{k}' for a,k in re.findall(r'(?:\bv|ability)\("(\w+)", "([\w-]+)"\)', src) if not has(f'abilities.{a}.{k}')]
tech = ''.join(open(f).read() for f in glob.glob('src/main/java/dev/jjk/tech/*.java'))
for a in re.findall(r'\badd\("(\w+)"', tech):
    bad += [f'{a}.{k}' for k in ('cost','cooldown','unlock') if not has(f'abilities.{a}.{k}')]
assert not bad, f'missing config keys: {sorted(set(bad))}'
def eff(raw): return raw * (1 - min(20, max(4, 20 - raw/5))/25) * (1 - 12/25)
def raw(want):
    lo, hi = 0.0, 1000.0
    for _ in range(60):
        mid = (lo+hi)/2
        lo, hi = (mid, hi) if eff(mid) < want else (lo, mid)
    return hi
print('config keys OK\n\n| Ability | vs P3 Netherite (HP) | Energy | Cooldown |\n|---|---|---|---|')
for name, a in cfg['abilities'].items():
    top = a['damage'] + a.get('missing-health-bonus', 0)
    if name in ('dismantle', 'cleave'): top *= cfg['passives']['finisher-multiplier']
    assert top <= cfg['combat']['max-hit'] < 20, name
    assert a['cost'] <= cfg['energy']['max'] and a['cooldown'] > 0, name
    if a['damage']: print(f"| {name} | {top:.1f} | {a['cost']} | {a['cooldown']}s |")
