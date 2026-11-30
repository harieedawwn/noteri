'use strict';
// 12-boot.js: Khởi động: hiệu ứng nhấn, ảnh nền, mở màn hình chính, service worker. Dòng 1296-1301 của index.html gốc.
// Script cổ điển, dùng chung phạm vi toàn cục với các file js/ khác (thứ tự nạp theo số đầu tên file).
// Hàm/const cấp cao: applyBg, bgo
/* Chống phá giao diện: không cho bôi đen chữ, hiện menu giữ-chạm hay kéo-thả ảnh/liên kết gốc của trình duyệt ở bất cứ đâu, trừ trong ô nhập chữ (input, textarea). Ngoài CSS (user-select) còn chặn ở đây để chắc chắn trên mọi WebView */
const isTI=t=>{const e=t&&t.nodeType===1?t:t&&t.parentElement;return!!(e&&e.closest&&e.closest('input,textarea,[contenteditable=""],[contenteditable="true"]'))};
document.addEventListener('selectstart',e=>{if(!isTI(e.target))e.preventDefault()},true);
document.addEventListener('contextmenu',e=>{if(!isTI(e.target))e.preventDefault()},true);
document.addEventListener('dragstart',e=>{if(!isTI(e.target))e.preventDefault()},true);
document.addEventListener('selectionchange',()=>{try{const a=document.activeElement,sl=getSelection();if(sl&&!sl.isCollapsed&&!(a&&(a.tagName==='INPUT'||a.tagName==='TEXTAREA')))sl.removeAllRanges()}catch(e){}});
document.addEventListener('pointerdown',e=>{const b=e.target.closest&&e.target.closest('.btn,.chip,.tile,.opt,.fab,.bt,.mb,.sbt,.nmc,#top .ib');if(!b||b.disabled)return;const r=b.getBoundingClientRect(),d=Math.max(r.width,r.height)*1.6,s=h('span',{class:'rp',style:`width:${d}px;height:${d}px;left:${e.clientX-r.left-d/2}px;top:${e.clientY-r.top-d/2}px`});b.append(s);setTimeout(()=>s.remove(),600)});
/* Độ phủ màu: chỉ làm mờ màu nền giao diện (--bg,--sf,--desk) khi có ảnh nền; ảnh nền giữ nguyên, không phủ lớp màu lên */
const bgo=()=>{const a=Math.round(Math.min(1,(T.bgo==null?.55:T.bgo)/.9)*100),s=document.documentElement.style;s.setProperty('--uip',a+'%');s.setProperty('--uiq',Math.max(a,45)+'%')};
/* Giao diện kính: html.gm + --glp (độ đặc %) + --glb (độ mờ px); CSS tự tắt blur khi data-na / np-lite */
function glApply(){const r=document.documentElement;r.classList.toggle('gm',!!T.gm);const gp=100-(T.glt==null?40:T.glt);r.style.setProperty('--glp',gp+'%');r.style.setProperty('--glq',Math.min(100,gp+20)+'%');r.style.setProperty('--glb',(T.glb==null?16:T.glb)+'px')}
async function applyBg(){let u=null;try{u=await get('bg')}catch(e){}const r=document.documentElement,b=$('#bgi');if(u&&typeof u==='string'){b.style.backgroundImage='url('+u+')';r.dataset.bg=1}else{b.style.backgroundImage='';delete r.dataset.bg}bgo()}
glApply();applyBg();home();(async()=>{try{M=await get('meta')||M;M.docs.filter(d=>d.deleted).forEach(d=>{del('d:'+d.id);del('p:'+d.id);del('r:'+d.id);del('i:'+d.id);del('a:'+d.id)});M.docs=M.docs.filter(d=>!d.deleted);M.folders=M.folders.filter(f=>!f.deleted);home()}catch(e){}})();
try{if(navigator.storage&&navigator.storage.persist)navigator.storage.persist().catch(()=>{})}catch(e){}
if('serviceWorker'in navigator)navigator.serviceWorker.register('sw.js').catch(()=>{});

/* Adaptive lite mode: sample frame time only while pointer/scroll is active; ~1s of >24ms frames adds html.np-lite (CSS only, no behaviour change) */
(()=>{try{const de=document.documentElement;if(de.classList.contains('np-lite')||!window.requestAnimationFrame)return;let on=0,last=0,ema=16,jank=0,lastEv=0,id=0;const evs=['pointerdown','pointermove','wheel','scroll'];
const stop=()=>{on=0;id=0};
const fin=()=>{de.classList.add('np-lite');evs.forEach(n=>removeEventListener(n,ping,true))};
const loop=t=>{if(!on)return;const d=t-last;last=t;if(d>0&&d<120){ema=ema*.8+d*.2;if(ema>24)jank+=d;else jank=0;if(jank>=1000){stop();fin();return}}else jank=0;if(t-lastEv>200){stop();return}id=requestAnimationFrame(loop)};
function ping(){lastEv=performance.now();if(on||document.hidden)return;on=1;last=lastEv;ema=16;jank=0;id=requestAnimationFrame(loop)}
evs.forEach(n=>addEventListener(n,ping,{capture:true,passive:true}))}catch(e){}})();
