"""Prints every failed test with its message and the first frames of our own code."""
import glob, xml.etree.ElementTree as E
for f in glob.glob('app/build/test-results/testDebugUnitTest/*.xml'):
    for t in E.parse(f).getroot().iter('testcase'):
        for x in t.findall('failure'):
            lines = (x.text or '').splitlines()
            print('FAILED', t.get('classname'), t.get('name'), '|', (x.get('message') or '')[:500])
            for l in [l.strip() for l in lines if 'vn.noteri' in l][:5]: print('   ', l)
