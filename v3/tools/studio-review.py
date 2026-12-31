"""Build a single offline review page with the same local renderer as Android.
Run StudioTest first. The browser is only a camera on ten exported chapters.
"""
import json
import re
import argparse
from pathlib import Path

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument('output', nargs='?', type=Path, default=Path('V3-Match-Studio.html'))
parser.add_argument('--plant', action='store_true', help='Open at the halfway point of the site C plant.')
args = parser.parse_args()

app = Path(__file__).resolve().parents[1] / 'app'
stage = app / 'src/main/assets/studio'
frames = app / 'build/studio'
replays = [json.loads((frames / (game+'.json')).read_text()) for game in ('river', 'wire', 'cinnabar', 'lantern_row', 'opening', 'return', 'lane', 'defuse', 'firefight', 'clash')]
src = (stage / 'index.html').read_text().replace("script-src 'self'", "script-src 'unsafe-inline'")
def embed(match):
    script = (stage / match[1]).read_text()
    return '<script>' + script.replace('</script>', r'<\/script>') + '</script>'
src = re.sub(r'<script src="([^"]+)"></script>', embed, src)
src = src.replace('</body></html>', '')
src += '<!--'+(stage / 'THREE-LICENSE.txt').read_text()+'-->'
src += '<script>const openAtPlant='+json.dumps(args.plant)+';const replays='+json.dumps(replays, separators=(',', ':')).replace('<', r'\u003c')+'</script>'
src += Path(__file__).with_name("review-controls.html").read_text()
args.output.write_text(src)
