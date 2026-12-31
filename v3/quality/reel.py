"""Two real time-ordered gameplay recordings. Fixed sampling, no frame generation."""
from pathlib import Path
import sys,json
out=Path(sys.argv[1])
for name,chapter in [('Breachwire',7),('Sundertide',9)]:
    plan=[]
    for i in range(121):
        tick=i/2
        if chapter==7:
            camera=('third',5,1) if tick<11 else ('map',5,1) if tick<22 else ('follow',4,1.1) if tick<29 else ('first',5,1) if tick<41 else ('follow',5,1.25) if tick<50 else ('follow',11,1.24)
        else:
            camera=('map',4,1) if tick<6 or tick>=42 else ('follow',9,1.34) if tick<20 else ('follow',4,1.44) if tick<31 else ('follow',9,1.12)
        plan.append([chapter,camera[0],camera[1],tick,camera[2],7,-1,576,324])
    (out/(name+'.json')).write_text(json.dumps(plan))
