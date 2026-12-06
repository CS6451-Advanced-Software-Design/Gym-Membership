"""Our Python implementation of selected MicroValid tests for four business services.

Formulas follow the MicroValid source (github.com/michelcojocaru/MasterProject, logic/*Checker.java):
  Cv-based tests:  score = |Cv - 1| * 10, Cv = population std dev / mean
  Dependencies:    10.0 if balanced (at most one service with no outward calls and at most one change
                   between neighbouring counts), otherwise the Cv formula
  SCC:             (number of strongly connected components / number of services) * 10
  Entities:        fails (0.0) if a type name repeats across services (application entry points excluded).
                   We also report the result for domain packages alone and the all-type balance score.
Bands from the paper (§III-B): [0, 5] failed, (5, 7.5] acceptable, (7.5, 10] good.

The gateway is left out: it only routes requests and owns no domain classes.

Run from the repo root:  python3 report/part2/metrics/microvalid.py
Writes report/part2/metrics/microvalid.md and microvalid.svg.
"""

import re
import statistics
from collections import defaultdict
from pathlib import Path

ROOT = Path('code/part2/microservices')
OUT = Path('report/part2/metrics')
SERVICES = ['member', 'membership', 'scheduling', 'billing']
TARGET_BY_URI = {'MEMBER_URI': 'member', 'MEMBERSHIP_URI': 'membership', 'BILLING_URI': 'billing',
                 'SCHEDULING_URI': 'scheduling'}
ENDPOINT = re.compile(r'@(Get|Post|Put|Patch|Delete)Mapping')
FIELD = re.compile(r'^\s+(private|protected|public)?\s*(final\s+)?[\w<>, ?\[\]]+\s+\w+\s*(=[^;]*)?;', re.M)
TYPE = re.compile(r'^(?:public\s+)?(?:abstract\s+|final\s+|sealed\s+)*(class|record|interface|enum)\s+(\w+)(?:<[^>]*>)?\s*(\([^)]*\))?', re.M)


def sources(service: str) -> list[Path]:
    return sorted((ROOT / service / 'src/main/java').rglob('*.java'))


def lines_of_code(path: Path) -> int:
    count = 0
    in_comment = False
    for line in path.read_text().splitlines():
        text = line.strip()
        if in_comment:
            in_comment = '*/' not in text
            continue
        if text.startswith('/*'):
            in_comment = '*/' not in text
            continue
        if text and not text.startswith('//'):
            count += 1
    return count


def nanoentities(text: str) -> int:
    fields = len(FIELD.findall(text))
    components = sum(len([c for c in m.group(3)[1:-1].split(',') if c.strip()]) for m in TYPE.finditer(text) if m.group(3))
    return fields + components


def outward(service: str) -> dict[str, set[str]]:
    """Target service -> the types sent or received on that relation (records and *Json types in its adapter)."""
    http = ROOT / service / 'src/main/java/gym' / service / 'adapter/http'
    configuration = (http / 'HttpClientConfiguration.java').read_text() if (http / 'HttpClientConfiguration.java').exists() else ''
    relations = defaultdict(set)
    for adapter, target in re.findall(r'new (Http\w+)\(client\(services, services\.(\w+)\(\)', configuration):
        text = (http / f'{adapter}.java').read_text()
        shared = set(re.findall(r'\b(\w+Json)\b', text)) | set(re.findall(r'\brecord (\w+)', text)) \
            | set(re.findall(r'\.body\((\w+)\.class\)', text)) | set(re.findall(r'ParameterizedTypeReference<List<(\w+)>>', text))
        relations[target] |= shared
    return relations


def configured_targets(service: str) -> set[str]:
    text = ''.join(p.read_text() for p in (ROOT / service / 'src/main/resources').glob('application*.properties'))
    return {TARGET_BY_URI[u] for u in re.findall(r'([A-Z]+_URI)', text) if u in TARGET_BY_URI} - {service}


def cv_score(values: list[int] | list[float]) -> tuple[float, float]:
    mean = statistics.fmean(values)
    cv = statistics.pstdev(values) / mean if mean else 0.0
    return cv, round(abs(cv - 1) * 10, 1)


def balanced(values: list[int]) -> bool:
    terminal = sum(1 for v in values if v == 0)
    differences = sum(1 for a, b in zip(values, values[1:]) if a != b)
    return terminal <= 1 and differences <= 1


def tarjan(graph: dict[str, set[str]]) -> list[list[str]]:
    index, low, stack, on_stack, components, counter = {}, {}, [], set(), [], [0]

    def visit(node: str) -> None:
        index[node] = low[node] = counter[0]
        counter[0] += 1
        stack.append(node)
        on_stack.add(node)
        for nxt in sorted(graph[node]):
            if nxt not in index:
                visit(nxt)
                low[node] = min(low[node], low[nxt])
            elif nxt in on_stack:
                low[node] = min(low[node], index[nxt])
        if low[node] == index[node]:
            component = []
            while True:
                top = stack.pop()
                on_stack.discard(top)
                component.append(top)
                if top == node:
                    break
            components.append(sorted(component))

    for node in sorted(graph):
        if node not in index:
            visit(node)
    return components


def band(score: float) -> str:
    return 'failed' if score <= 5.0 else 'acceptable' if score <= 7.5 else 'good'


def chart(rows: list[tuple[str, float]]) -> str:
    width, bar, gap, left, top = 640, 22, 10, 230, 20
    height = top + len(rows) * (bar + gap) + 40
    scale = (width - left - 40) / 10
    parts = [f'<svg xmlns="http://www.w3.org/2000/svg" width="{width}" height="{height}" '
             f'font-family="Helvetica, Arial, sans-serif" font-size="12">',
             f'<rect width="{width}" height="{height}" fill="white"/>']
    for limit in (5.0, 7.5):
        x = left + limit * scale
        parts.append(f'<line x1="{x}" y1="{top - 6}" x2="{x}" y2="{height - 30}" stroke="#999" stroke-dasharray="4 3"/>')
    for start, end, label in ((0, 5.0, 'failed'), (5.0, 7.5, 'acceptable'), (7.5, 10, 'good')):
        parts.append(f'<text x="{left + (start + end) / 2 * scale}" y="{height - 14}" text-anchor="middle" fill="#555">{label}</text>')
    for i, (name, score) in enumerate(rows):
        y = top + i * (bar + gap)
        fill = {'failed': '#333', 'acceptable': '#888', 'good': '#ccc'}[band(score)]
        parts.append(f'<text x="{left - 8}" y="{y + bar / 2 + 4}" text-anchor="end">{name}</text>')
        parts.append(f'<rect x="{left}" y="{y}" width="{max(score, 0.05) * scale}" height="{bar}" fill="{fill}" stroke="#333"/>')
        parts.append(f'<text x="{left + max(score, 0.05) * scale + 6}" y="{y + bar / 2 + 4}">{score:.1f}</text>')
    parts.append('</svg>')
    return '\n'.join(parts)


def repeated_names(types_by_service: dict[str, set[str]]) -> dict[str, list[str]]:
    owners = defaultdict(list)
    for service, names in types_by_service.items():
        for name in names:
            if not name.endswith('Application'):
                owners[name].append(service)
    return {name: services for name, services in owners.items() if len(services) > 1}


def entity_score(types_by_service: dict[str, set[str]], duplicates: dict[str, list[str]]) -> tuple[float, float]:
    cv, score = cv_score([len(names) for names in types_by_service.values()])
    return cv, 0.0 if duplicates else score


def main() -> None:
    loc, classes, nano, endpoints, graph, relations = {}, {}, {}, {}, {}, {}
    domain_classes = {}
    for service in SERVICES:
        files = sources(service)
        text = [f.read_text() for f in files]
        loc[service] = sum(lines_of_code(f) for f in files)
        classes[service], domain_classes[service] = set(), set()
        domain = ROOT / service / 'src/main/java/gym' / service / 'domain'
        for path, source in zip(files, text):
            names = {match.group(2) for match in TYPE.finditer(source)}
            classes[service].update(names)
            if domain in path.parents:
                domain_classes[service].update(names)
        nano[service] = sum(nanoentities(t) for t in text)
        endpoints[service] = sum(len(ENDPOINT.findall(t)) for t in text)
        calls = outward(service)
        graph[service] = set(calls) | configured_targets(service)
        for target, shared in calls.items():
            relations[(service, target)] = len(shared)

    duplicates = repeated_names(classes)
    domain_duplicates = repeated_names(domain_classes)

    out_counts = [len(graph[s]) for s in SERVICES]
    components = tarjan(graph)
    tests = {}
    tests['Granularity: lines of code'] = cv_score([loc[s] for s in SERVICES])
    tests['Granularity: nanoentities'] = cv_score([nano[s] for s in SERVICES])
    tests['Coupling: dependencies'] = (cv_score(out_counts)[0], 10.0 if balanced(out_counts) else cv_score(out_counts)[1])
    tests['Coupling: SCC'] = (None, round(len(components) / len(SERVICES) * 10, 1))
    tests[f'Entities: all types ({len(duplicates)} repeated names)'] = entity_score(classes, duplicates)
    tests[f'Entities: domain ({len(domain_duplicates)} repeated names)'] = entity_score(domain_classes, domain_duplicates)
    tests['Entities: all types, balance only'] = cv_score([len(classes[s]) for s in SERVICES])
    tests['Cohesion: relations'] = cv_score(list(relations.values()))
    tests['Cohesion: responsibilities'] = cv_score([endpoints[s] for s in SERVICES])

    incoming = {s: sum(1 for t in SERVICES if s in graph[t]) for s in SERVICES}

    md = ['<!-- Generated by microvalid.py. Do not edit by hand. -->', '',
          '| Service | LoC | Classes | Nanoentities | Endpoints | Calls out (Ce) | Called by (Ca) | Instability I = Ce/(Ca+Ce) |',
          '| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |']
    for s in SERVICES:
        ce, ca = len(graph[s]), incoming[s]
        md.append(f'| {s} | {loc[s]} | {len(classes[s])} | {nano[s]} | {endpoints[s]} | {ce} ({", ".join(sorted(graph[s]))}) '
                  f'| {ca} | {ce / (ca + ce):.2f} |')
    md += ['', '| Relation | Shared JSON types |', '| --- | ---: |']
    md += [f'| {a} → {b} | {n} |' for (a, b), n in sorted(relations.items())]
    md += ['', '| Test | Cv | Score (0–10) | Band |', '| --- | ---: | ---: | --- |']
    for name, (cv, score) in tests.items():
        md.append(f'| {name} | {"" if cv is None else f"{cv:.2f}"} | {score:.1f} | {band(score)} |')
    md += ['', 'Strongly connected components: ' + '; '.join('{' + ', '.join(c) + '}' for c in components), '',
           'Type names found in more than one service: ' +
           ('; '.join(f'{n} ({", ".join(s)})' for n, s in sorted(duplicates.items())) or 'none')]
    md += ['', 'Repeated names within domain packages: ' + (', '.join(sorted(domain_duplicates)) or 'none')]
    (OUT / 'microvalid.md').write_text('\n'.join(md) + '\n')
    (OUT / 'microvalid.svg').write_text(chart([(n, s) for n, (_, s) in tests.items()]))
    print('\n'.join(md))


if __name__ == '__main__':
    main()
