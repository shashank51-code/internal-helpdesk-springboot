#!/usr/bin/env python3
"""Run repeatable HTTP smoke checks against a fresh local/synthetic demo only. No external requests."""
import argparse,csv,datetime,json,re,sys,urllib.request,urllib.error,http.cookiejar,urllib.parse
from pathlib import Path
p=argparse.ArgumentParser();p.add_argument('--url',default='http://localhost:8080');p.add_argument('--report',default='docs/api-smoke-results.csv');a=p.parse_args()
BASE=a.url.rstrip('/');run=datetime.datetime.now(datetime.timezone.utc).isoformat();results=[]
class Session:
 def __init__(self):self.cookies=http.cookiejar.CookieJar();self.opener=urllib.request.build_opener(urllib.request.HTTPCookieProcessor(self.cookies),urllib.request.ProxyHandler({}))
 def call(self,method,path,body=None,form=False,csrf=True):
  h={'Accept':'application/json'}
  if method not in ('GET','HEAD') and csrf:
   r,b=self.call('GET','/api/csrf');assert r==200,b;h[b['headerName']]=b['token']
  data=None
  if body is not None:
   h['Content-Type']='application/x-www-form-urlencoded' if form else 'application/json';data=urllib.parse.urlencode(body).encode() if form else json.dumps(body).encode()
  req=urllib.request.Request(BASE+path,data=data,headers=h,method=method)
  try:
   with self.opener.open(req,timeout=12) as r: code,text=r.status,r.read().decode()
  except urllib.error.HTTPError as e:code,text=e.code,e.read().decode()
  try:content=json.loads(text) if text else None
  except json.JSONDecodeError:content=text
  return code,content
 def login(self,user):return self.call('POST','/login',{'username':user,'password':'DemoPass!2026'},form=True)

def check(cid,session,method,path,expected,description,body=None,verify=lambda data:True,form=False,csrf=True):
 try:
  code,data=session.call(method,path,body,form,csrf);passed=code==expected and bool(verify(data));evidence=json.dumps(data,ensure_ascii=False)[:650] if data is not None else '<empty>'
 except Exception as e:code='error';data=None;passed=False;evidence=str(e)
 # CSRF token intentionally omitted; no private data in test fixtures.
 if path=='/api/csrf' and isinstance(data,dict):evidence='CSRF token issued; value redacted.'
 results.append([cid,method,path,description,expected,code,'PASS' if passed else 'FAIL',evidence,run]);print(f'{cid}: {method} {path} → {code} ({"PASS" if passed else "FAIL"})',flush=True)
 return data

guest=Session();agent=Session();owner=Session();other=Session()
check('H01',guest,'GET','/actuator/health',200,'Health status UP',verify=lambda d:d['status']=='UP')
check('H02',guest,'GET','/api/csrf',200,'Session security token provided',verify=lambda d:len(d['token'])>10)
check('H03',guest,'GET','/api/tickets',401,'Unauthenticated queue rejected')
check('H04',agent,'POST','/login',204,'Agent signs in',{'username':'agent','password':'DemoPass!2026'},form=True)
check('H05',owner,'POST','/login',204,'Requester signs in',{'username':'requester','password':'DemoPass!2026'},form=True)
check('H06',other,'POST','/login',204,'Another requester signs in',{'username':'requester2','password':'DemoPass!2026'},form=True)
check('H07',agent,'GET','/api/session',200,'Agent role and safe DTO',verify=lambda d:d['role']=='AGENT' and 'passwordHash' not in d)
people=check('H08',agent,'GET','/api/staff',200,'Assignable agents/admin',verify=lambda d:{u['username'] for u in d}>={'agent','agent2','admin'})
check('H09',owner,'GET','/api/staff',403,'Requester cannot list staff')
check('H10',agent,'GET','/api/dashboard',200,'Dashboard counts reconcile',verify=lambda d:d['total']==d['open']+d['inProgress']+d['resolved']+d['closed'] and d['pending']==d['open']+d['inProgress'])
check('H11',agent,'GET','/api/tickets?size=10',200,'Queue paginated',verify=lambda d:len(d['items'])<=10)
sample={'title':'Synthetic API smoke '+datetime.datetime.now().strftime('%H%M%S'),'description':'Synthetic request for automated API verification only.','category':'SOFTWARE','priority':'MEDIUM'}
check('H12',owner,'POST','/api/tickets',400,'Short title rejected',{**sample,'title':'x'},verify=lambda d:'title' in d['fields'])
check('H13',owner,'POST','/api/tickets',403,'Missing CSRF rejected',sample,csrf=False)
new=check('H14',owner,'POST','/api/tickets',201,'Create valid ticket, state OPEN',sample,verify=lambda d:d['status']=='OPEN' and d['requester']['username']=='requester')
if not new or not isinstance(new,dict) or 'id' not in new or not people:sys.exit('Unable to continue lifecycle: creation or staff lookup failed; preserve partial output.')
id=new['id'];path=f'/api/tickets/{id}';byname={u['username']:u['id'] for u in people}
check('H15',owner,'GET',path,200,'Requester reads own ticket',verify=lambda d:d['id']==id)
check('H16',other,'GET',path,404,'Other requester cannot access ticket')
check('H17',agent,'GET','/api/tickets?'+urllib.parse.urlencode({'q':new['reference'],'status':'OPEN','size':5}),200,'Filter by ticket ID and OPEN',verify=lambda d:d['totalElements']==1 and d['items'][0]['id']==id)
check('H18',agent,'PATCH',path+'/status',409,'Reject skip from OPEN to RESOLVED',{'status':'RESOLVED'})
check('H19',agent,'PATCH',path+'/status',409,'Assignment required before work',{'status':'IN_PROGRESS'})
check('H20',owner,'PATCH',path+'/assignment',403,'Requester cannot assign',{'assigneeId':byname['agent']})
check('H21',agent,'PATCH',path+'/assignment',200,'Assign to agent',{'assigneeId':byname['agent']},verify=lambda d:d['assignee']['username']=='agent')
check('H22',agent,'PATCH',path+'/assignment',200,'Reassign to second agent',{'assigneeId':byname['agent2']},verify=lambda d:d['assignee']['username']=='agent2')
check('H23',agent,'PATCH',path+'/priority',200,'Escalate priority',{'priority':'URGENT'},verify=lambda d:d['priority']=='URGENT')
check('H24',agent,'PATCH',path+'/status',200,'Start work',{'status':'IN_PROGRESS'},verify=lambda d:d['status']=='IN_PROGRESS')
check('H25',owner,'POST',path+'/comments',201,'Post comment on own ticket',{'body':'Synthetic verification note.'},verify=lambda d:d['author']['username']=='requester')
check('H26',agent,'GET',path+'/comments',200,'Comment persisted',verify=lambda d:d[0]['body']=='Synthetic verification note.')
check('H27',other,'GET',path+'/comments',404,'Other requester cannot read comments')
check('H28',agent,'PATCH',path+'/status',200,'Resolve ticket',{'status':'RESOLVED'},verify=lambda d:d['status']=='RESOLVED' and bool(d['resolvedAt']))
check('H29',agent,'PATCH',path+'/status',200,'Close ticket',{'status':'CLOSED'},verify=lambda d:d['status']=='CLOSED' and bool(d['closedAt']))
check('H30',owner,'POST',path+'/comments',409,'Closed ticket rejects new comments',{'body':'Do not modify closed tickets.'})
check('H31',agent,'GET',path+'/history',200,'Audit history contains all lifecycle events',verify=lambda d: {'CREATED','ASSIGNED','PRIORITY_CHANGED','STATUS_CHANGED','COMMENTED'}<={e['action'] for e in d})
check('H32',agent,'POST','/logout',204,'Agent signs out')
check('H33',agent,'GET','/api/session',401,'Session no longer authenticated')
# Public registration; use unique synthetic accounts per run.
newcomer=Session(); username='signup_'+datetime.datetime.now().strftime('%H%M%S%f'); password='SignupTest123!'
reg={'username':username,'displayName':'Synthetic Requester','password':password}
check('S01',newcomer,'POST','/api/signup',400,'Invalid registration rejected',{**reg,'username':'x!','password':'tiny'},verify=lambda d:'username' in d['fields'])
check('S02',newcomer,'POST','/api/signup',400,'Privileged role injection rejected',{**reg,'role':'ADMIN'})
check('S03',newcomer,'POST','/api/signup',403,'Signup requires CSRF',reg,csrf=False)
check('S04',newcomer,'POST','/api/signup',201,'New requester account created; password absent',reg,verify=lambda d:d['role']=='REQUESTER' and d['username']==username and 'passwordHash' not in d and 'password' not in d)
check('S05',newcomer,'POST','/api/signup',409,'Case-insensitive duplicate username rejected',{**reg,'username':username.upper()})
check('S06',newcomer,'POST','/login',204,'New account can sign in',{'username':username,'password':password},form=True)
check('S07',newcomer,'GET','/api/session',200,'New session is requester only',verify=lambda d:d['role']=='REQUESTER' and d['username']==username)
check('S08',newcomer,'GET','/api/dashboard',200,'Fresh requester dashboard has no tickets',verify=lambda d:d['total']==0)
check('S09',newcomer,'GET',path,404,'New requester cannot see another requester ticket')
check('S10',newcomer,'GET','/api/staff',403,'New requester cannot access staff')
check('S11',newcomer,'POST','/api/tickets',201,'New requester can create own request',sample,verify=lambda d:d['requester']['username']==username)
check('S12',newcomer,'POST','/logout',204,'New requester signs out')
check('S13',newcomer,'GET','/api/session',401,'New session invalidated after logout')
report=Path(a.report);report.parent.mkdir(exist_ok=True,parents=True)
with report.open('w',newline='',encoding='utf-8') as f:
 w=csv.writer(f);w.writerow(['Test case','Method','Actual URL path','Expected behavior','Expected HTTP','Actual HTTP','Result','Response evidence (truncated)','Timestamp UTC']);w.writerows(results)
passed=sum(r[6]=='PASS' for r in results);print(f'{passed}/{len(results)} HTTP checks passed; report: {report}');sys.exit(passed!=len(results))
