"""Summarise the professional timeline archive linked from MATCH_BENCHMARKS.md."""
import csv,zipfile,io,statistics as s,sys
z=zipfile.ZipFile(sys.argv[1])
def records(n):return csv.DictReader(io.TextIOWrapper(z.open(n+'.csv'), encoding='latin1'))
games={g['Address']:[int(g['gamelength']),[],[],[]] for g in records('matchinfo') if int(g['Year'])in (2017,2018)}
for i,k in enumerate(['structures','kills','monsters'],1):
 for row in records(k):
  if row['Address'] in games and (i!=1 or row['Team'].endswith("Towers")) and row['Time']:
   games[row['Address']][i].append(float(row['Time']))
d=[x for x in games.values() if all(x) and x[0]>15 and 0<min(x[1])<=x[0] and 0<min(x[2])<x[0] and 0<min(x[3])<x[0]]
print('total',len(games),len(d))
for label, f in zip(("minutes","tower","tower fraction","first kill","kill fraction","neutral","neutral fraction","towers","kills","early kills"), [lambda x:x[0],lambda x:min(x[1]),lambda x:min(x[1])/x[0],lambda x:min(x[2]),lambda x:min(x[2])/x[0],lambda x:min(x[3]),lambda x:min(x[3])/x[0],lambda x:len(x[1]),lambda x:len(x[2]),lambda x:sum(t<.2*x[0] for t in x[2])]):
 l=[f(x) for x in d]
 print(label,end=" ")
 print('mean',round(s.mean(l),3),'quartiles',s.quantiles(l,n=4))
print('first tower before 20%, 25%, 33.3%, before neutral capture',*[sum(min(x[1])<f*x[0] for x in d) for f in [.2,.25,1/3]],sum(min(x[1])<min(x[3]) for x in d))
