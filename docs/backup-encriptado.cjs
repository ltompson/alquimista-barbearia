// Backup PostgreSQL 18 -> CMS AuthEnvelopedData (AES-256-GCM).
// Apenas certificado publico necessario para exportar. Nunca grava dump aberto.
'use strict';
const fs=require('node:fs'), path=require('node:path');
const {spawn}=require('node:child_process');
const {pipeline}=require('node:stream/promises');
const {randomUUID,X509Certificate}=require('node:crypto');
const IMAGE='postgres:18@sha256:64c8b0d31e4ab6ea665e8426ea406a94bf52de3c05b3a4a8bf713704eefa9328';
async function main(){
 const [openssl,destination,cert,fingerprint]=process.argv.slice(2);
 const e=process.env;
 const local=e.ALQUIMISTA_BACKUP_FIXTURE==='1' && e.PGHOST==='backup-fixture' &&
    e.PGDATABASE==='backup_fixture' && /^alq-backup-qa-[a-f0-9]+$/.test(e.ALQUIMISTA_QA_NETWORK||'');
 if(!openssl||!destination||!cert||!/^[a-f0-9]{64}$/i.test(fingerprint||'')) throw Error('Informe OpenSSL, destino absoluto, certificado publico e SHA256 do certificado.');
 if(!path.isAbsolute(destination)||!path.isAbsolute(cert)) throw Error('Destino e certificado precisam ser absolutos.');
 const repo=fs.realpathSync(path.resolve(__dirname,'..')),dir=fs.realpathSync(destination);
 const rel=path.relative(repo,dir);
 if(!rel||(!rel.startsWith('..'+path.sep)&&rel!=='..'&&!path.isAbsolute(rel)))throw Error('Destino dentro do repositorio recusado.');
 const publicCert=fs.realpathSync(cert);
 const pem=fs.readFileSync(publicCert,'utf8');
 if(pem.includes('PRIVATE KEY'))throw Error('Use somente certificado publico.');
 const x=new X509Certificate(pem);
 if(x.fingerprint256.replaceAll(':','').toLowerCase()!==fingerprint.toLowerCase())throw Error('Fingerprint do certificado divergente.');
 if(Date.parse(x.validFrom)>Date.now()||Date.parse(x.validTo)<Date.now())throw Error('Certificado fora da validade.');
 if(x.publicKey.asymmetricKeyType!=='rsa'||x.publicKey.asymmetricKeyDetails.modulusLength<2048)throw Error('Certificado RSA de pelo menos 2048 bits exigido.');
 if(!e.PGHOST||!e.PGDATABASE||!e.PGUSER||e.PGPASSWORD||e.PGSERVICE||e.PGSERVICEFILE)throw Error('Configure PGHOST, PGDATABASE, PGUSER e passfile; sem PGPASSWORD ou PGSERVICE.');
 if(!local&&(!/^[a-z0-9.-]+\.neon\.tech$/i.test(e.PGHOST)||e.PGHOST.includes('-pooler.')||e.PGSSLMODE!=='verify-full'))throw Error('Producao exige endpoint direto Neon e TLS verify-full.');
 const mount=(file,target)=>{
   if(!file||!path.isAbsolute(file))throw Error('Caminho absoluto de arquivo protegido obrigatorio.');
   const real=fs.realpathSync(file);
   if(real.includes(',')||!fs.statSync(real).isFile())throw Error('Arquivo de configuracao invalido.');
   const r=path.relative(repo,real);
   if(!r||(!r.startsWith('..'+path.sep)&&r!=='..'&&!path.isAbsolute(r)))throw Error('Arquivo privado dentro do repositorio recusado.');
   return ['--mount','type=bind,source='+real+',target='+target+',readonly'];
 };
 const args=['run','--rm','--pull=never','--network',local?e.ALQUIMISTA_QA_NETWORK:'bridge',
   '--entrypoint','sh','-e','PGHOST='+e.PGHOST,'-e','PGPORT='+(e.PGPORT||'5432'),
   '-e','PGDATABASE='+e.PGDATABASE,'-e','PGUSER='+e.PGUSER,'-e','PGSSLMODE='+(local?'disable':'verify-full'),
   ...mount(e.PGPASSFILE,'/run/backup-passfile')];
 if(!local)args.push(...mount(e.PGSSLROOTCERT,'/run/backup-ca'),'-e','PGSSLROOTCERT=/run/backup-ca');
 args.push(IMAGE,'-ec','umask 077; cp /run/backup-passfile /tmp/backup.pgpass; chmod 600 /tmp/backup.pgpass; export PGPASSFILE=/tmp/backup.pgpass; exec pg_dump --no-password --format=custom --no-owner --no-privileges');
 const name='alquimista-'+new Date().toISOString().replace(/[:.]/g,'-')+'-'+randomUUID();
 const tmp=path.join(dir,name+'.partial'),out=path.join(dir,name+'.dump.cms');
 const childEnv=Object.fromEntries(Object.entries(e).filter(([k])=>!k.toUpperCase().startsWith('PG')));
 let dump,encrypt;
 function result(c,label){return new Promise((resolve,reject)=>{c.once('error',()=>reject(Error(label+' nao iniciou.')));c.once('close',code=>code===0?resolve():reject(Error(label+' falhou (codigo '+code+').')));});}
 try{
   dump=spawn('docker',args,{env:childEnv,stdio:['ignore','pipe','ignore'],windowsHide:true});
   encrypt=spawn(openssl,['cms','-encrypt','-binary','-aes-256-gcm','-stream','-outform','DER','-recip',publicCert,'-keyopt','rsa_padding_mode:oaep','-keyopt','rsa_oaep_md:sha256'],{env:childEnv,stdio:['pipe','pipe','ignore'],windowsHide:true});
   await Promise.all([result(dump,'pg_dump'),result(encrypt,'OpenSSL'),pipeline(dump.stdout,encrypt.stdin),pipeline(encrypt.stdout,fs.createWriteStream(tmp,{flags:'wx',mode:0o600}))]);
   if(!fs.statSync(tmp).size)throw Error('Backup vazio.');
   fs.renameSync(tmp,out);
   console.log('Backup criptografado criado: '+path.basename(out));
 }catch(err){dump?.kill();encrypt?.kill();try{fs.unlinkSync(tmp)}catch{}throw err;}
}
main().catch(e=>{console.error(e.message);process.exitCode=1;});
