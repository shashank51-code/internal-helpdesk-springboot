#!/usr/bin/env python3
"""Browser end-to-end verification against a locally-running synthetic demo."""
import argparse,datetime,json
from pathlib import Path
from playwright.sync_api import sync_playwright,expect
p=argparse.ArgumentParser();p.add_argument('--url',default='http://localhost:8080');p.add_argument('--chromium',default='/usr/bin/chromium');p.add_argument('--output',default='docs/screenshots');a=p.parse_args()
out=Path(a.output);out.mkdir(parents=True,exist_ok=True)
report=[]
def passed(s):report.append(s);print('PASS',s,flush=True)
with sync_playwright() as p:
 browser=p.chromium.launch(executable_path=a.chromium,headless=True,args=['--no-sandbox','--disable-dev-shm-usage'])
 page=browser.new_page(viewport={'width':1440,'height':1000},device_scale_factor=1)
 page.on('pageerror',lambda e: print('BROWSER EXCEPTION',e,flush=True))
 page.goto(a.url,wait_until='domcontentloaded',timeout=30000)
 expect(page.get_by_role('heading',name='Welcome back.')).to_be_visible(timeout=20000);page.screenshot(path=str(out/'01-sign-in.png'),full_page=True);passed('Login view rendered')
 page.get_by_role('button',name='Create an account').click();expect(page.get_by_role('heading',name='Create your requester account')).to_be_visible();page.screenshot(path=str(out/'05-signup.png'),full_page=True);passed('Signup opens from public login')
 signupname='browser_signup_'+datetime.datetime.now().strftime('%H%M%S%f')
 page.locator('#signupName').fill('Synthetic Signup');page.locator('#signupUsername').fill(signupname);page.locator('#signupPassword').fill('SignupDemo123!');page.locator('#signupConfirm').fill('Different123!');page.get_by_role('button',name='Create account',exact=True).click();expect(page.locator('#signupError')).to_have_text('Passwords do not match.');passed('Signup password mismatch rejected')
 page.locator('#signupConfirm').fill('SignupDemo123!');page.get_by_role('button',name='Create account',exact=True).click();expect(page.locator('#signupDialog')).not_to_be_visible(timeout=15000);expect(page.locator('#username')).to_have_value(signupname);passed('Signup succeeds and returns to sign in')
 page.locator('#password').fill('SignupDemo123!');page.get_by_role('button',name='Sign in',exact=False).click();expect(page.get_by_text('Hello, Synthetic.')).to_be_visible(timeout=20000);expect(page.locator('#metricTotal')).to_have_text('0');expect(page.locator('button[data-nav=unassigned]')).not_to_be_visible();page.screenshot(path=str(out/'06-new-requester.png'),full_page=True);passed('New requester signs in with isolated empty dashboard')
 page.get_by_role('button',name='Sign out',exact=True).click();expect(page.get_by_role('heading',name='Welcome back.')).to_be_visible();passed('New requester signs out')
 page.get_by_role('button',name='Support agent',exact=True).click();expect(page.get_by_text('Hello, Avery.')).to_be_visible(timeout=20000);expect(page.locator('#metricTotal')).not_to_have_text('—');expect(page.locator('#ticketRows tr').first).to_be_visible();page.screenshot(path=str(out/'02-dashboard.png'),full_page=True);passed('Agent login; live metrics and queue render')
 page.get_by_role('button',name='+ New ticket').click();expect(page.get_by_role('dialog')).to_be_visible()
 title='Synthetic browser smoke '+datetime.datetime.now().strftime('%H%M%S')
 page.locator('#ticketTitle').fill(title);page.locator('#ticketDescription').fill('Synthetic browser QA check: create, assign, status and comment lifecycle.');page.locator('#ticketCategory').select_option('SOFTWARE');page.locator('#ticketPriority').select_option('HIGH');page.get_by_role('button',name='Create ticket →').click();expect(page.locator('#detailTitle')).to_have_text(title,timeout=20000);expect(page.locator('#detailRef')).to_have_text(__import__('re').compile('HD-\\d+'));passed('Ticket created through form')
 page.locator('#assignSelect').select_option(label='Avery Patel');page.get_by_role('button',name='Assign',exact=True).click();expect(page.get_by_text('Unassigned → Avery Patel')).to_be_visible(timeout=15000);passed('Assign ticket through detail UI')
 page.locator('#prioritySelect').select_option('URGENT');page.get_by_role('button',name='Update',exact=True).click();expect(page.locator('#detailContent .badge.URGENT')).to_be_visible(timeout=15000);passed('Priority escalation')
 page.get_by_role('button',name='Change status',exact=True).click();expect(page.locator('#detailContent .badge.IN_PROGRESS')).to_be_visible(timeout=15000);passed('Lifecycle OPEN → IN_PROGRESS')
 page.locator('#commentText').fill('Synthetic browser test completed this step.');page.get_by_role('button',name='Post comment').click();expect(page.get_by_text('Synthetic browser test completed this step.',exact=True)).to_be_visible(timeout=15000);page.screenshot(path=str(out/'03-ticket-detail.png'),full_page=True);passed('Comment appears in conversation, activity log')
 page.get_by_role('button',name='Change status',exact=True).click();expect(page.locator('#detailContent .badge.RESOLVED')).to_be_visible(timeout=15000);page.locator('#statusSelect').select_option('CLOSED');page.get_by_role('button',name='Change status',exact=True).click();expect(page.locator('#detailContent .badge.CLOSED')).to_be_visible(timeout=15000);expect(page.get_by_text('Closed tickets are read-only.')).to_be_visible();passed('Resolve and close; closed ticket read-only')
 page.get_by_role('button',name='Close ticket').click();page.locator('#search').fill(title);expect(page.locator('#ticketResultCount')).to_have_text('1 ticket',timeout=15000);expect(page.locator('#ticketRows .ticket-link')).to_have_text(title);passed('Search finds exact created ticket')
 page.get_by_role('button',name='Sign out',exact=True).click();expect(page.get_by_role('heading',name='Welcome back.')).to_be_visible();page.get_by_role('button',name='Requester',exact=True).click();expect(page.get_by_text('Hello, Jordan.')).to_be_visible(timeout=15000);expect(page.locator('button[data-nav=unassigned]')).not_to_be_visible();passed('Requester login has restricted navigation')
 page.set_viewport_size({'width':390,'height':844});page.wait_for_timeout(350);page.screenshot(path=str(out/'04-mobile-overview.png'),full_page=True);width=page.evaluate('document.documentElement.scrollWidth');assert width<=390,f'Mobile horizontal overflow: {width}';passed('Mobile layout width fits viewport')
 browser.close()
(out/'ui-smoke.json').write_text(json.dumps({'timestamp':datetime.datetime.now(datetime.timezone.utc).isoformat(),'baseUrl':a.url,'checks':report,'passed':len(report)},indent=2))
print(f'{len(report)}/{len(report)} UI checks passed',flush=True)
