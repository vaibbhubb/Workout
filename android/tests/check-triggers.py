"""Source guard for activity triggers. Run alongside the JVM tests."""
from pathlib import Path
import re
folder=Path(__file__).resolve().parents[1]/'app/src/in/vaibbhubb/workout'
main=(folder/'MainActivity.java').read_text()
code='\n'.join(p.read_text() for p in folder.glob('*.java'))
assert code.count('CloudSync.run(')==1
assert code.count('syncNow')==2
assert 'button("Sync now",true,()->{' in main and 'else syncNow();' in main
assert 'CloudSync.run(' in main.split('private void syncNow(){')[1].split('private void estimatorSettings')[0]
assert 'syncQueued' not in code
assert code.count('EstimateClient.request(')==1
assert main.count('estimate(approved)')==1
assert 'estimate(approved)' in main.split('void onActivityResult')[1].split('private Bitmap downsample')[0]
assert 'photoConsent.finish(r==CAMERA,c==RESULT_OK)' in main
assert 'PhotoConsent.allowed(approved' in main
assert 'automatic?"":limit(n,180),automatic?"":limit(p,220),automatic?"":limit(a,300)' in main
assert 'button("Save meal",true,this::saveMeal)' in main and main.count('saveMeal')==2
assert 'button("Choose photo",false,this::picker)' in main
assert 'this::estimate)' in main
assert 'trainingCatalog.days.get(day)' in main
assert 'program.minutes>0)renderDailyCardio(program)' in main
assert 'training_cards_v1' not in main and main.count('training_cards_ppl_v1')==3
assert 'Total reps (both sides)' in main and 'Total hold seconds' in main
print('Manual sync, camera, gallery, no auto-save and manual estimate source guards passed')
