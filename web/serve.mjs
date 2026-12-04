import http from 'node:http';
import {readFile} from 'node:fs/promises';
import {fileURLToPath} from 'node:url';
import path from 'node:path';
const root=fileURLToPath(new URL('.',import.meta.url));
const types={'.html':'text/html','.js':'text/javascript','.css':'text/css','.svg':'image/svg+xml','.ttf':'font/ttf','.json':'application/json'};
http.createServer(async(req,res)=>{try {const name=decodeURIComponent(new URL(req.url,'http://localhost').pathname).replace(/^\/Sir-KG\//,'/');const file=path.resolve(root,'.'+(name.endsWith('/')?name+'index.html':name));if(!file.startsWith(root)||file.includes('node_modules'))throw Error();const data=await readFile(file);res.writeHead(200,{'Content-Type':types[path.extname(file)]??'text/plain','Cache-Control':'no-store'});res.end(data);}catch{res.writeHead(404);res.end('Not found');}}).listen(47132,'127.0.0.1',()=>console.log('Sir KG: http://127.0.0.1:47132/Sir-KG/'));
