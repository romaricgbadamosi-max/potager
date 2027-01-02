# Prépare les écrans (site/app et assets), puis fabrique et signe l'APK.  usage : construit.py <version des écrans> [--apk]
import sys,hashlib,json,os,re,shutil,subprocess as sp
from PIL import Image
V=int(sys.argv[1]);R='../repo';os.makedirs(R+'/app',exist_ok=True)
def net(t):
    t,n=re.subn(r"if\('serviceWorker'in navigator.*?\n",'\n',t);t=re.sub(r'<link[^>]+(manifest|apple-touch-icon|rel="icon")[^>]*>','',t);return t
f={}
for n in('index.html','tour.html'):
    b=net(open(f'{R}/{n}',encoding='utf-8').read()).encode();assert b'serviceWorker' not in b
    f[n]=hashlib.sha256(b).hexdigest()
    for d in(R+'/app','assets/www'):open(f'{d}/{n}','wb').write(b)
for d in(R+'/app','assets/www'):json.dump({'v':V,'appli':1,'fichiers':f},open(d+'/maj.json','w'),indent=1)
if '--apk' not in sys.argv:sys.exit()
open('assets/racines.pem','w').write(''.join(open('/etc/ssl/certs/'+c+'.pem').read() for c in('ISRG_Root_X1','ISRG_Root_X2','DigiCert_Global_Root_G2','DigiCert_Global_Root_G3','USERTrust_RSA_Certification_Authority','USERTrust_ECC_Certification_Authority')))
for q,s in(('mdpi',48),('hdpi',72),('xhdpi',96),('xxhdpi',144),('xxxhdpi',192)):
    os.makedirs('res/mipmap-'+q,exist_ok=True);Image.open(R+'/icon.png').convert('RGBA').resize((s,s),Image.LANCZOS).save(f'res/mipmap-{q}/icone.png')
J='/usr/lib/android-sdk/platforms/android-23/android.jar';shutil.rmtree('out',ignore_errors=True);os.makedirs('out/cls')
r=lambda *a:sp.run(a,check=True)
r('aapt','package','-f','-m','-J','out','-M','AndroidManifest.xml','-S','res','-A','assets','-I',J,'-F','out/a.apk')
src=['out/R.java' if os.path.exists('out/R.java') else 'out/app/potager/R.java']+[f'src/app/potager/{x}' for x in os.listdir('src/app/potager')]
r('javac','-nowarn','-Xlint:-options','-source','8','-target','8','-bootclasspath',J,'-encoding','UTF-8','-d','out/cls',*src)
r('dalvik-exchange','--dex','--min-sdk-version=23','--output=out/classes.dex','out/cls')
sp.run(['aapt','add','a.apk','classes.dex'],check=True,cwd='out')
r('zipalign','-f','4','out/a.apk','out/b.apk')
if not os.path.exists('cle/potager.jks'):
    os.makedirs('cle',exist_ok=True);import secrets;m=secrets.token_urlsafe(18);open('cle/mot-de-passe.txt','w').write(m)
    r('keytool','-genkeypair','-keystore','cle/potager.jks','-storetype','PKCS12','-storepass',m,'-alias','potager','-keyalg','RSA','-keysize','2048','-validity','14600','-dname','CN=Le Potager')
r('apksigner','sign','--ks','cle/potager.jks','--ks-pass','file:cle/mot-de-passe.txt','--min-sdk-version','23','--v1-signing-enabled','true','--v2-signing-enabled','true','--v3-signing-enabled','false','--out','Le-Potager.apk','out/b.apk')
r('apksigner','verify','--verbose','--min-sdk-version','23','Le-Potager.apk')
