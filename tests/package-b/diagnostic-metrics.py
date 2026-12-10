"""Summarize exported technical timings; never emit the input's free text or identities.

These are application callbacks, not acoustic or screen-to-touch measurements.
p95 uses nearest rank. One sample is shown honestly, not treated as a latency SLA.
"""
import argparse
import json
import math
import statistics
from collections import defaultdict

LABELS = {
    'LOCAL_MEDIA': 'getUserMedia request to tracks available (not first preview frame)',
    'FIRST_REMOTE_VIDEO_FRAME': 'WebView boot to first remote frame (includes human answer delay)',
    'NATIVE_GATE_DECISION': 'Native speech gate request to WebView decision',
}

def summarize(lines, version):
    samples = defaultdict(list)
    for line in lines:
        try:
            row = json.loads(line)
        except (ValueError, TypeError):
            continue
        if not isinstance(row, dict) or row.get('app') != version:
            continue
        event = row.get('event')
        details = row.get('details', {})
        if event not in LABELS or not isinstance(details, dict):
            continue
        # Failed microphone gates must not masquerade as successful speech starts.
        if event == 'NATIVE_GATE_DECISION' and details.get('audio') is not True:
            continue
        value = details.get('ms')
        if isinstance(value, bool) or not isinstance(value, (int, float)) or not math.isfinite(value) or not 0 <= value <= 3600000:
            continue
        samples[event].append(value)
    return [dict(event=event, meaning=LABELS[event], n=len(values),
                 medianMs=statistics.median(values),
                 p95Ms=sorted(values)[math.ceil(.95 * len(values)) - 1])
            for event, values in sorted(samples.items())]

if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('diagnostics')
    parser.add_argument('--version', default='1.2.876')
    args = parser.parse_args()
    with open(args.diagnostics, encoding='utf-8-sig') as source:
        print(json.dumps({'version': args.version, 'metrics': summarize(source, args.version),
                          'limits': 'Technical callbacks only. No acoustic, perceived echo, touch-to-display or two-way speech latency claim.'}, indent=2))
