"""Build a single offline review page with the same local renderer as Android.
Run StudioTest first. The browser is only a camera on eight exported chapters.
"""
import json
import re
import sys
from pathlib import Path

app = Path(__file__).resolve().parents[1] / 'app'
stage = app / 'src/main/assets/studio'
frames = app / 'build/studio'
replays = [json.loads((frames / (game+'.json')).read_text()) for game in ('river', 'wire', 'cinnabar', 'lantern_row', 'opening', 'return', 'lane', 'defuse')]
src = (stage / 'index.html').read_text().replace("script-src 'self'", "script-src 'unsafe-inline'")
def embed(match):
    script = (stage / match[1]).read_text()
    return '<script>' + script.replace('</script>', r'<\/script>') + '</script>'
src = re.sub(r'<script src="([^"]+)"></script>', embed, src)
src = src.replace('</body></html>', '')
src += '<!--'+(stage / 'THREE-LICENSE.txt').read_text()+'-->'
src += '<script>const replays='+json.dumps(replays, separators=(',', ':')).replace('<', r'\u003c')+'</script>'
src += Path(__file__).with_name("review-controls.html").read_text()
Path(sys.argv[1] if len(sys.argv)>1 else 'V3-Match-Studio.html').write_text(src)
