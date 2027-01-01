"""Exercise every comparison and its phone layout in offline Chromium."""
from pathlib import Path
import shutil
import sys
from playwright.sync_api import sync_playwright

lab = Path(sys.argv[1])
with sync_playwright() as p:
    browser = p.chromium.launch(executable_path=shutil.which('chromium'),
        args=['--disable-dev-shm-usage', '--disable-background-networking'])
    page = browser.new_page(offline=True, viewport=dict(width=400, height=920))
    errors = []
    page.on('pageerror', lambda error: errors.append(str(error)))
    page.on('request', lambda req: errors.append(req.url[:80]) if not req.url.startswith('data:') else None)
    page.set_content((lab/'comparison.html').read_text(), timeout=180000)
    for width, height in [(400, 920), (920, 400), (860, 946), (946, 860)]:
        page.set_viewport_size(dict(width=width, height=height))
        count = page.evaluate("""async () => {
            let views=0;
            for (const tab of tabs) {
                tab.click();
                if (group.length!==18) throw Error('Missing scene');
                for(let i=0;i<group.length;i++) {
                    choices.selectedIndex=i;
                    choices.dispatchEvent(new Event('change'));
                    const a=el('before'), b=el('after'), row=group[i];
                    await Promise.all([a.decode(), b.decode()]);
                    if (a.src!==row.before || b.src!==row.after || row.game!==tab.textContent ||
                        a.naturalWidth!==b.naturalWidth || a.naturalHeight!==b.naturalHeight ||
                        document.body.scrollWidth>innerWidth+1) throw Error('Bad comparison '+row.label);
                    views++;
                }
                el('next').click();
                if(at!==0) throw Error('Forward wrap');
                el('prev').click();
                if(at!==group.length-1) throw Error('Reverse wrap');
            }
            return views;
        }""")
        print(width, height, count, errors, flush=True)
        if count != 36 or errors:
            raise RuntimeError(errors or 'Missing comparisons')
        if width == 860:
            page.evaluate("load('Breachwire');show(10)")
            page.screenshot(path=lab/'comparison-view.jpg')
    browser.close()
