import {execFileSync} from 'node:child_process';
import {createServer} from 'node:http';
import {readFile,mkdir,writeFile} from 'node:fs/promises';
import {fileURLToPath} from 'node:url';
import {chromium} from '@playwright/test';
import {fixture} from './parity-fixture.mjs';
const root=fileURLToPath(new URL('../../',import.meta.url)),out=new URL('../test-results/parity-original/',import.meta.url);await mkdir(out,{recursive:true});
const baseline={};for(const name of ['app.js','style.css','model.js','index.html'])baseline[name]=execFileSync('git',['--git-dir=.git','--work-tree=.','show',`60e42f3:web/${name}`],{cwd:root});
const server=createServer(async(req,res)=>{const name=req.url.replace('/Sir-KG/','')||'index.html';try{const data=baseline[name]||await readFile(new URL('../'+name,import.meta.url));res.setHeader('content-type',name.endsWith('.js')?'text/javascript':name.endsWith('.css')?'text/css':name.endsWith('.html')?'text/html':name.endsWith('.svg')?'image/svg+xml':'font/ttf');res.end(data);}catch{res.writeHead(404);res.end();}});await new Promise((resolve,reject)=>{server.on('error',reject);server.listen(47173,'127.0.0.1',resolve);});
const browser=await chromium.launch({headless:true});try{const page=await browser.newPage({viewport:{width:412,height:915}});await page.goto('http://127.0.0.1:47173/Sir-KG/');await page.evaluate(b=>localStorage.setItem('sir-kg.web.book.v1',JSON.stringify(b)),fixture());await page.reload();await page.screenshot({path:fileURLToPath(new URL('workouts-before.png',out))});await page.locator('[data-action="edit-workout"]').first().click();await page.screenshot({path:fileURLToPath(new URL('editor-before.png',out))});await writeFile(new URL('provenance.txt',out),'Rendered unchanged source from Git 60e42f3, isolated temporary browser; synthetic fixture.');console.log('Captured original 60e42f3 website');}finally{await browser.close();await new Promise(r=>server.close(r));}
