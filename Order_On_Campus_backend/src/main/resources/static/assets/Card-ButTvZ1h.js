import{At as e,B as t,Cn as n,Ct as r,Dt as i,Et as a,Fn as o,Ft as s,St as c,U as l,Ut as u,Y as d,a as f,cn as p,fn as m,jt as h,kt as g,on as _,pn as v,q as y,qt as b,rn as x,t as S,tn as C,un as w,wt as T,z as E}from"./light-C4GSTmSC.js";import{t as D}from"./use-rtl-BcthT2Pc.js";import{i as O,l as k,n as A,s as j,t as M,u as N}from"./fade-in.cssr-CDCn-WiB.js";function P(e){return e.composedPath()[0]||null}function F(e){return e.composedPath()[0]}var I={mousemoveoutside:new WeakMap,clickoutside:new WeakMap};function ee(e,t,n){if(e===`mousemoveoutside`){let e=e=>{t.contains(F(e))||n(e)};return{mousemove:e,touchstart:e}}else if(e===`clickoutside`){let e=!1,r=n=>{e=!t.contains(F(n))},i=r=>{e&&(t.contains(F(r))||n(r))};return{mousedown:r,mouseup:i,touchstart:r,touchend:i}}return console.error(`[evtd/create-trap-handler]: name \`${e}\` is invalid. This could be a bug of evtd.`),{}}function L(e,t,n){let r=I[e],i=r.get(t);i===void 0&&r.set(t,i=new WeakMap);let a=i.get(n);return a===void 0&&i.set(n,a=ee(e,t,n)),a}function R(e,t,n,r){if(e===`mousemoveoutside`||e===`clickoutside`){let i=L(e,t,n);return Object.keys(i).forEach(e=>{B(e,document,i[e],r)}),!0}return!1}function te(e,t,n,r){if(e===`mousemoveoutside`||e===`clickoutside`){let i=L(e,t,n);return Object.keys(i).forEach(e=>{V(e,document,i[e],r)}),!0}return!1}function z(){if(typeof window>`u`)return{on:()=>{},off:()=>{}};let e=new WeakMap,t=new WeakMap;function n(){e.set(this,!0)}function r(){e.set(this,!0),t.set(this,!0)}function i(e,t,n){let r=e[t];return e[t]=function(){return n.apply(e,arguments),r.apply(e,arguments)},e}function a(e,t){e[t]=Event.prototype[t]}let o=new WeakMap,s=Object.getOwnPropertyDescriptor(Event.prototype,`currentTarget`);function c(){return o.get(this)??null}function l(e,t){s!==void 0&&Object.defineProperty(e,"currentTarget",{configurable:!0,enumerable:!0,get:t??s.get})}let u={bubble:{},capture:{}},d={};function f(){let s=function(s){let{type:d,eventPhase:f,bubbles:p}=s,m=F(s);if(f===2)return;let h=f===1?`capture`:`bubble`,g=m,_=[];for(;g===null&&(g=window),_.push(g),g!==window;)g=g.parentNode||null;let v=u.capture[d],y=u.bubble[d];if(i(s,`stopPropagation`,n),i(s,`stopImmediatePropagation`,r),l(s,c),h===`capture`){if(v===void 0)return;for(let n=_.length-1;n>=0&&!e.has(s);--n){let e=_[n],r=v.get(e);if(r!==void 0){o.set(s,e);for(let e of r){if(t.has(s))break;e(s)}}if(n===0&&!p&&y!==void 0){let n=y.get(e);if(n!==void 0)for(let e of n){if(t.has(s))break;e(s)}}}}else if(h===`bubble`){if(y===void 0)return;for(let n=0;n<_.length&&!e.has(s);++n){let e=_[n],r=y.get(e);if(r!==void 0){o.set(s,e);for(let e of r){if(t.has(s))break;e(s)}}}}a(s,`stopPropagation`),a(s,`stopImmediatePropagation`),l(s)};return s.displayName=`evtdUnifiedHandler`,s}function p(){let e=function(e){let{type:t,eventPhase:n}=e;if(n!==2)return;let r=d[t];r!==void 0&&r.forEach(t=>t(e))};return e.displayName=`evtdUnifiedWindowEventHandler`,e}let m=f(),h=p();function g(e,t){let n=u[e];return n[t]===void 0&&(n[t]=new Map,window.addEventListener(t,m,e===`capture`)),n[t]}function _(e){return d[e]===void 0&&(d[e]=new Set,window.addEventListener(e,h)),d[e]}function v(e,t){let n=e.get(t);return n===void 0&&e.set(t,n=new Set),n}function y(e,t,n,r){let i=u[t][n];if(i!==void 0){let t=i.get(e);if(t!==void 0&&t.has(r))return!0}return!1}function b(e,t){let n=d[e];return!!(n!==void 0&&n.has(t))}function x(e,t,n,r){let i;if(i=typeof r==`object`&&r.once===!0?a=>{S(e,t,i,r),n(a)}:n,R(e,t,i,r))return;let a=v(g(r===!0||typeof r==`object`&&r.capture===!0?`capture`:`bubble`,e),t);if(a.has(i)||a.add(i),t===window){let t=_(e);t.has(i)||t.add(i)}}function S(e,t,n,r){if(te(e,t,n,r))return;let i=r===!0||typeof r==`object`&&r.capture===!0,a=i?`capture`:`bubble`,o=g(a,e),s=v(o,t);if(t===window&&!y(t,i?`bubble`:`capture`,e,n)&&b(e,n)){let t=d[e];t.delete(n),t.size===0&&(window.removeEventListener(e,h),d[e]=void 0)}s.has(n)&&s.delete(n),s.size===0&&o.delete(t),o.size===0&&(window.removeEventListener(e,m,a===`capture`),u[a][e]=void 0)}return{on:x,off:S}}var{on:B,off:V}=z(),H=(typeof window>`u`?!1:/iPad|iPhone|iPod/.test(navigator.platform)||navigator.platform===`MacIntel`&&navigator.maxTouchPoints>1)&&!window.MSStream;function ne(){return H}function re(e){let t={isDeactivated:!1},n=!1;return p(()=>{if(t.isDeactivated=!1,!n){n=!0;return}e()}),m(()=>{t.isDeactivated=!0,n||=!0}),t}function ie(e){let{left:t,right:n,top:r,bottom:i}=k(e);return`${r} ${t} ${i} ${n}`}function U(e){return Object.keys(e)}var W=C({render(){var e;return(e=this.$slots).default?.call(e)}}),ae={railInsetHorizontalBottom:`auto 2px 4px 2px`,railInsetHorizontalTop:`4px 2px auto 2px`,railInsetVerticalRight:`2px 4px 2px auto`,railInsetVerticalLeft:`2px auto 2px 4px`,railColor:`transparent`};function G(e){let{scrollbarColor:t,scrollbarColorHover:n,scrollbarHeight:r,scrollbarWidth:i,scrollbarBorderRadius:a}=e;return Object.assign(Object.assign({},ae),{height:r,width:i,borderRadius:a,color:t,colorHover:n})}var oe={name:`Scrollbar`,common:S,self:G},se=T(`scrollbar`,`
 overflow: hidden;
 position: relative;
 z-index: auto;
 height: 100%;
 width: 100%;
`,[r(`>`,[T(`scrollbar-container`,`
 width: 100%;
 overflow: scroll;
 height: 100%;
 min-height: inherit;
 max-height: inherit;
 scrollbar-width: none;
 `,[r(`&::-webkit-scrollbar, &::-webkit-scrollbar-track-piece, &::-webkit-scrollbar-thumb`,`
 width: 0;
 height: 0;
 display: none;
 `),r(`>`,[T(`scrollbar-content`,`
 box-sizing: border-box;
 min-width: 100%;
 `)])])]),r(`>, +`,[T(`scrollbar-rail`,`
 position: absolute;
 pointer-events: none;
 user-select: none;
 background: var(--n-scrollbar-rail-color);
 -webkit-user-select: none;
 `,[i(`horizontal`,`
 height: var(--n-scrollbar-height);
 `,[r(`>`,[a(`scrollbar`,`
 height: var(--n-scrollbar-height);
 border-radius: var(--n-scrollbar-border-radius);
 right: 0;
 `)])]),i(`horizontal--top`,`
 top: var(--n-scrollbar-rail-top-horizontal-top); 
 right: var(--n-scrollbar-rail-right-horizontal-top); 
 bottom: var(--n-scrollbar-rail-bottom-horizontal-top); 
 left: var(--n-scrollbar-rail-left-horizontal-top); 
 `),i(`horizontal--bottom`,`
 top: var(--n-scrollbar-rail-top-horizontal-bottom); 
 right: var(--n-scrollbar-rail-right-horizontal-bottom); 
 bottom: var(--n-scrollbar-rail-bottom-horizontal-bottom); 
 left: var(--n-scrollbar-rail-left-horizontal-bottom); 
 `),i(`vertical`,`
 width: var(--n-scrollbar-width);
 `,[r(`>`,[a(`scrollbar`,`
 width: var(--n-scrollbar-width);
 border-radius: var(--n-scrollbar-border-radius);
 bottom: 0;
 `)])]),i(`vertical--left`,`
 top: var(--n-scrollbar-rail-top-vertical-left); 
 right: var(--n-scrollbar-rail-right-vertical-left); 
 bottom: var(--n-scrollbar-rail-bottom-vertical-left); 
 left: var(--n-scrollbar-rail-left-vertical-left); 
 `),i(`vertical--right`,`
 top: var(--n-scrollbar-rail-top-vertical-right); 
 right: var(--n-scrollbar-rail-right-vertical-right); 
 bottom: var(--n-scrollbar-rail-bottom-vertical-right); 
 left: var(--n-scrollbar-rail-left-vertical-right); 
 `),i(`disabled`,[r(`>`,[a(`scrollbar`,`pointer-events: none;`)])]),r(`>`,[a(`scrollbar`,`
 z-index: 1;
 position: absolute;
 cursor: pointer;
 pointer-events: all;
 background-color: var(--n-scrollbar-color);
 transition: background-color .2s var(--n-scrollbar-bezier);
 `,[M(),r(`&:hover`,`background-color: var(--n-scrollbar-color-hover);`)])])])])]),K=C({name:`Scrollbar`,props:Object.assign(Object.assign({},f.props),{duration:{type:Number,default:0},scrollable:{type:Boolean,default:!0},xScrollable:Boolean,trigger:{type:String,default:`hover`},useUnifiedContainer:Boolean,triggerDisplayManually:Boolean,container:Function,content:Function,containerClass:String,containerStyle:[String,Object],contentClass:[String,Array],contentStyle:[String,Object],horizontalRailStyle:[String,Object],verticalRailStyle:[String,Object],onScroll:Function,onWheel:Function,onResize:Function,internalOnUpdateScrollLeft:Function,internalHoistYRail:Boolean,internalExposeWidthCssVar:Boolean,yPlacement:{type:String,default:`right`},xPlacement:{type:String,default:`bottom`}}),inheritAttrs:!1,setup(e){let{mergedClsPrefixRef:r,inlineThemeDisabled:i,mergedRtlRef:a}=t(e),s=D(`Scrollbar`,a,r),c=o(null),l=o(null),u=o(null),d=o(null),p=o(null),m=o(null),h=o(null),g=o(null),_=o(null),y=o(null),x=o(null),S=o(0),C=o(0),T=o(!1),O=o(!1),A=!1,M=!1,N,F,I=0,ee=0,L=0,R=0,te=ne(),z=f(`Scrollbar`,`-scrollbar`,se,oe,e,r),H=b(()=>{let{value:e}=g,{value:t}=m,{value:n}=y;return e===null||t===null||n===null?0:Math.min(e,n*e/t+j(z.value.self.width)*1.5)}),U=b(()=>`${H.value}px`),W=b(()=>{let{value:e}=_,{value:t}=h,{value:n}=x;return e===null||t===null||n===null?0:n*e/t+j(z.value.self.height)*1.5}),ae=b(()=>`${W.value}px`),G=b(()=>{let{value:e}=g,{value:t}=S,{value:n}=m,{value:r}=y;if(e===null||n===null||r===null)return 0;{let i=n-e;return i?t/i*(r-H.value):0}}),K=b(()=>`${G.value}px`),ce=b(()=>{let{value:e}=_,{value:t}=C,{value:n}=h,{value:r}=x;if(e===null||n===null||r===null)return 0;{let i=n-e;return i?t/i*(r-W.value):0}}),le=b(()=>`${ce.value}px`),q=b(()=>{let{value:e}=g,{value:t}=m;return e!==null&&t!==null&&t>e}),J=b(()=>{let{value:e}=_,{value:t}=h;return e!==null&&t!==null&&t>e}),Y=b(()=>{let{trigger:t}=e;return t===`none`||T.value}),ue=b(()=>{let{trigger:t}=e;return t===`none`||O.value}),X=b(()=>{let{container:t}=e;return t?t():l.value}),de=b(()=>{let{content:t}=e;return t?t():u.value}),Z=(t,n)=>{if(!e.scrollable)return;if(typeof t==`number`){Q(t,n??0,0,!1,`auto`);return}let{left:r,top:i,index:a,elSize:o,position:s,behavior:c,el:l,debounce:u=!0}=t;(r!==void 0||i!==void 0)&&Q(r??0,i??0,0,!1,c),l===void 0?a!==void 0&&o!==void 0?Q(0,a*o,o,u,c):s===`bottom`?Q(0,2**53-1,0,!1,c):s===`top`&&Q(0,0,0,!1,c):Q(0,l.offsetTop,l.offsetHeight,u,c)},fe=re(()=>{e.container||Z({top:S.value,left:C.value})}),pe=()=>{fe.isDeactivated||$()},me=t=>{if(fe.isDeactivated)return;let{onResize:n}=e;n&&n(t),$()},he=(t,n)=>{if(!e.scrollable)return;let{value:r}=X;r&&(typeof t==`object`?r.scrollBy(t):r.scrollBy(t,n||0))};function Q(e,t,n,r,i){let{value:a}=X;if(a){if(r){let{scrollTop:r,offsetHeight:o}=a;if(t>r){t+n<=r+o||a.scrollTo({left:e,top:t+n-o,behavior:i});return}}a.scrollTo({left:e,top:t,behavior:i})}}function ge(){xe(),Se(),$()}function _e(){ve()}function ve(){ye(),be()}function ye(){F!==void 0&&window.clearTimeout(F),F=window.setTimeout(()=>{O.value=!1},e.duration)}function be(){N!==void 0&&window.clearTimeout(N),N=window.setTimeout(()=>{T.value=!1},e.duration)}function xe(){N!==void 0&&window.clearTimeout(N),T.value=!0}function Se(){F!==void 0&&window.clearTimeout(F),O.value=!0}function Ce(t){let{onScroll:n}=e;n&&n(t),we()}function we(){let{value:e}=X;e&&(S.value=e.scrollTop,C.value=e.scrollLeft*(s?.value?-1:1))}function Te(){let{value:e}=de;e&&(m.value=e.offsetHeight,h.value=e.offsetWidth);let{value:t}=X;t&&(g.value=t.offsetHeight,_.value=t.offsetWidth);let{value:n}=p,{value:r}=d;n&&(x.value=n.offsetWidth),r&&(y.value=r.offsetHeight)}function Ee(){let{value:e}=X;e&&(S.value=e.scrollTop,C.value=e.scrollLeft*(s?.value?-1:1),g.value=e.offsetHeight,_.value=e.offsetWidth,m.value=e.scrollHeight,h.value=e.scrollWidth);let{value:t}=p,{value:n}=d;t&&(x.value=t.offsetWidth),n&&(y.value=n.offsetHeight)}function $(){e.scrollable&&(e.useUnifiedContainer?Ee():(Te(),we()))}function De(e){return!c.value?.contains(P(e))}function Oe(e){e.preventDefault(),e.stopPropagation(),M=!0,B(`mousemove`,window,ke,!0),B(`mouseup`,window,Ae,!0),ee=C.value,L=s?.value?window.innerWidth-e.clientX:e.clientX}function ke(t){if(!M)return;N!==void 0&&window.clearTimeout(N),F!==void 0&&window.clearTimeout(F);let{value:n}=_,{value:r}=h,{value:i}=W;if(n===null||r===null)return;let a=(s?.value?window.innerWidth-t.clientX-L:t.clientX-L)*(r-n)/(n-i),o=r-n,c=ee+a;c=Math.min(o,c),c=Math.max(c,0);let{value:l}=X;if(l){l.scrollLeft=c*(s?.value?-1:1);let{internalOnUpdateScrollLeft:t}=e;t&&t(c)}}function Ae(e){e.preventDefault(),e.stopPropagation(),V(`mousemove`,window,ke,!0),V(`mouseup`,window,Ae,!0),M=!1,$(),De(e)&&ve()}function je(e){e.preventDefault(),e.stopPropagation(),A=!0,B(`mousemove`,window,Me,!0),B(`mouseup`,window,Ne,!0),I=S.value,R=e.clientY}function Me(e){if(!A)return;N!==void 0&&window.clearTimeout(N),F!==void 0&&window.clearTimeout(F);let{value:t}=g,{value:n}=m,{value:r}=H;if(t===null||n===null)return;let i=(e.clientY-R)*(n-t)/(t-r),a=n-t,o=I+i;o=Math.min(a,o),o=Math.max(o,0);let{value:s}=X;s&&(s.scrollTop=o)}function Ne(e){e.preventDefault(),e.stopPropagation(),V(`mousemove`,window,Me,!0),V(`mouseup`,window,Ne,!0),A=!1,$(),De(e)&&ve()}n(()=>{let{value:e}=J,{value:t}=q,{value:n}=r,{value:i}=p,{value:a}=d;i&&(e?i.classList.remove(`${n}-scrollbar-rail--disabled`):i.classList.add(`${n}-scrollbar-rail--disabled`)),a&&(t?a.classList.remove(`${n}-scrollbar-rail--disabled`):a.classList.add(`${n}-scrollbar-rail--disabled`))}),v(()=>{e.container||$()}),w(()=>{N!==void 0&&window.clearTimeout(N),F!==void 0&&window.clearTimeout(F),V(`mousemove`,window,Me,!0),V(`mouseup`,window,Ne,!0)});let Pe=b(()=>{let{common:{cubicBezierEaseInOut:e},self:{color:t,colorHover:n,height:r,width:i,borderRadius:a,railInsetHorizontalTop:o,railInsetHorizontalBottom:c,railInsetVerticalRight:l,railInsetVerticalLeft:u,railColor:d}}=z.value,{top:f,right:p,bottom:m,left:h}=k(o),{top:g,right:_,bottom:v,left:y}=k(c),{top:b,right:x,bottom:S,left:C}=k(s?.value?ie(l):l),{top:w,right:T,bottom:E,left:D}=k(s?.value?ie(u):u);return{"--n-scrollbar-bezier":e,"--n-scrollbar-color":t,"--n-scrollbar-color-hover":n,"--n-scrollbar-border-radius":a,"--n-scrollbar-width":i,"--n-scrollbar-height":r,"--n-scrollbar-rail-top-horizontal-top":f,"--n-scrollbar-rail-right-horizontal-top":p,"--n-scrollbar-rail-bottom-horizontal-top":m,"--n-scrollbar-rail-left-horizontal-top":h,"--n-scrollbar-rail-top-horizontal-bottom":g,"--n-scrollbar-rail-right-horizontal-bottom":_,"--n-scrollbar-rail-bottom-horizontal-bottom":v,"--n-scrollbar-rail-left-horizontal-bottom":y,"--n-scrollbar-rail-top-vertical-right":b,"--n-scrollbar-rail-right-vertical-right":x,"--n-scrollbar-rail-bottom-vertical-right":S,"--n-scrollbar-rail-left-vertical-right":C,"--n-scrollbar-rail-top-vertical-left":w,"--n-scrollbar-rail-right-vertical-left":T,"--n-scrollbar-rail-bottom-vertical-left":E,"--n-scrollbar-rail-left-vertical-left":D,"--n-scrollbar-rail-color":d}}),Fe=i?E(`scrollbar`,void 0,Pe,e):void 0;return Object.assign(Object.assign({},{scrollTo:Z,scrollBy:he,sync:$,syncUnifiedContainer:Ee,handleMouseEnterWrapper:ge,handleMouseLeaveWrapper:_e}),{mergedClsPrefix:r,rtlEnabled:s,containerScrollTop:S,wrapperRef:c,containerRef:l,contentRef:u,yRailRef:d,xRailRef:p,needYBar:q,needXBar:J,yBarSizePx:U,xBarSizePx:ae,yBarTopPx:K,xBarLeftPx:le,isShowXBar:Y,isShowYBar:ue,isIos:te,handleScroll:Ce,handleContentResize:pe,handleContainerResize:me,handleYScrollMouseDown:je,handleXScrollMouseDown:Oe,containerWidth:_,cssVars:i?void 0:Pe,themeClass:Fe?.themeClass,onRender:Fe?.onRender})},render(){let{$slots:e,mergedClsPrefix:t,triggerDisplayManually:n,rtlEnabled:r,internalHoistYRail:i,yPlacement:a,xPlacement:o,xScrollable:c}=this;if(!this.scrollable)return e.default?.call(e);let l=this.trigger===`none`,d=(e,n)=>x(`div`,{ref:`yRailRef`,class:[`${t}-scrollbar-rail`,`${t}-scrollbar-rail--vertical`,`${t}-scrollbar-rail--vertical--${a}`,e],"data-scrollbar-rail":!0,style:[n||``,this.verticalRailStyle],"aria-hidden":!0},x(l?W:s,l?null:{name:`fade-in-transition`},{default:()=>this.needYBar&&this.isShowYBar&&!this.isIos?x(`div`,{class:`${t}-scrollbar-rail__scrollbar`,style:{height:this.yBarSizePx,top:this.yBarTopPx},onMousedown:this.handleYScrollMouseDown}):null})),f=()=>{var a;return(a=this.onRender)==null||a.call(this),x(`div`,_(this.$attrs,{role:`none`,ref:`wrapperRef`,class:[`${t}-scrollbar`,this.themeClass,r&&`${t}-scrollbar--rtl`],style:this.cssVars,onMouseenter:n?void 0:this.handleMouseEnterWrapper,onMouseleave:n?void 0:this.handleMouseLeaveWrapper}),[this.container?e.default?.call(e):x(`div`,{role:`none`,ref:`containerRef`,class:[`${t}-scrollbar-container`,this.containerClass],style:[this.containerStyle,this.internalExposeWidthCssVar?{"--n-scrollbar-current-width":N(this.containerWidth)}:void 0],onScroll:this.handleScroll,onWheel:this.onWheel},x(O,{onResize:this.handleContentResize},{default:()=>x(`div`,{ref:`contentRef`,role:`none`,style:[{width:this.xScrollable?`fit-content`:null},this.contentStyle],class:[`${t}-scrollbar-content`,this.contentClass]},e)})),i?null:d(void 0,void 0),c&&x(`div`,{ref:`xRailRef`,class:[`${t}-scrollbar-rail`,`${t}-scrollbar-rail--horizontal`,`${t}-scrollbar-rail--horizontal--${o}`],style:this.horizontalRailStyle,"data-scrollbar-rail":!0,"aria-hidden":!0},x(l?W:s,l?null:{name:`fade-in-transition`},{default:()=>this.needXBar&&this.isShowXBar&&!this.isIos?x(`div`,{class:`${t}-scrollbar-rail__scrollbar`,style:{width:this.xBarSizePx,right:r?this.xBarLeftPx:void 0,left:r?void 0:this.xBarLeftPx},onMousedown:this.handleXScrollMouseDown}):null}))])},p=this.container?f():x(O,{onResize:this.handleContainerResize},{default:f});return i?x(u,null,p,d(this.themeClass,this.cssVars)):p}}),ce=K,le={paddingSmall:`12px 16px 12px`,paddingMedium:`19px 24px 20px`,paddingLarge:`23px 32px 24px`,paddingHuge:`27px 40px 28px`,titleFontSizeSmall:`16px`,titleFontSizeMedium:`18px`,titleFontSizeLarge:`18px`,titleFontSizeHuge:`18px`,closeIconSize:`18px`,closeSize:`22px`};function q(e){let{primaryColor:t,borderRadius:n,lineHeight:r,fontSize:i,cardColor:a,textColor2:o,textColor1:s,dividerColor:c,fontWeightStrong:l,closeIconColor:u,closeIconColorHover:d,closeIconColorPressed:f,closeColorHover:p,closeColorPressed:m,modalColor:h,boxShadow1:g,popoverColor:_,actionColor:v}=e;return Object.assign(Object.assign({},le),{lineHeight:r,color:a,colorModal:h,colorPopover:_,colorTarget:t,colorEmbedded:v,colorEmbeddedModal:v,colorEmbeddedPopover:v,textColor:o,titleTextColor:s,borderColor:c,actionColor:v,titleFontWeight:l,closeColorHover:p,closeColorPressed:m,closeBorderRadius:n,closeIconColor:u,closeIconColorHover:d,closeIconColorPressed:f,fontSizeSmall:i,fontSizeMedium:i,fontSizeLarge:i,fontSizeHuge:i,boxShadow:g,borderRadius:n})}var J={name:`Card`,common:S,self:q},Y=T(`card-content`,`
 flex: 1;
 min-width: 0;
 box-sizing: border-box;
 padding: 0 var(--n-padding-left) var(--n-padding-bottom) var(--n-padding-left);
 font-size: var(--n-font-size);
`),ue=r([T(`card`,`
 font-size: var(--n-font-size);
 line-height: var(--n-line-height);
 display: flex;
 flex-direction: column;
 width: 100%;
 box-sizing: border-box;
 position: relative;
 border-radius: var(--n-border-radius);
 background-color: var(--n-color);
 color: var(--n-text-color);
 word-break: break-word;
 transition: 
 color .3s var(--n-bezier),
 background-color .3s var(--n-bezier),
 box-shadow .3s var(--n-bezier),
 border-color .3s var(--n-bezier);
 `,[c({background:`var(--n-color-modal)`}),i(`hoverable`,[r(`&:hover`,`box-shadow: var(--n-box-shadow);`)]),i(`content-segmented`,[r(`>`,[T(`card-content`,`
 padding-top: var(--n-padding-bottom);
 `),a(`content-scrollbar`,[r(`>`,[T(`scrollbar-container`,[r(`>`,[T(`card-content`,`
 padding-top: var(--n-padding-bottom);
 `)])])])])])]),i(`content-soft-segmented`,[r(`>`,[T(`card-content`,`
 margin: 0 var(--n-padding-left);
 padding: var(--n-padding-bottom) 0;
 `),a(`content-scrollbar`,[r(`>`,[T(`scrollbar-container`,[r(`>`,[T(`card-content`,`
 margin: 0 var(--n-padding-left);
 padding: var(--n-padding-bottom) 0;
 `)])])])])])]),i(`footer-segmented`,[r(`>`,[a(`footer`,`
 padding-top: var(--n-padding-bottom);
 `)])]),i(`footer-soft-segmented`,[r(`>`,[a(`footer`,`
 padding: var(--n-padding-bottom) 0;
 margin: 0 var(--n-padding-left);
 `)])]),r(`>`,[T(`card-header`,`
 box-sizing: border-box;
 display: flex;
 align-items: center;
 font-size: var(--n-title-font-size);
 padding:
 var(--n-padding-top)
 var(--n-padding-left)
 var(--n-padding-bottom)
 var(--n-padding-left);
 `,[a(`main`,`
 font-weight: var(--n-title-font-weight);
 transition: color .3s var(--n-bezier);
 flex: 1;
 min-width: 0;
 color: var(--n-title-text-color);
 `),a(`extra`,`
 display: flex;
 align-items: center;
 font-size: var(--n-font-size);
 font-weight: 400;
 transition: color .3s var(--n-bezier);
 color: var(--n-text-color);
 `),a(`close`,`
 margin: 0 0 0 8px;
 transition:
 background-color .3s var(--n-bezier),
 color .3s var(--n-bezier);
 `)]),a(`action`,`
 box-sizing: border-box;
 transition:
 background-color .3s var(--n-bezier),
 border-color .3s var(--n-bezier);
 background-clip: padding-box;
 background-color: var(--n-action-color);
 `),Y,T(`card-content`,[r(`&:first-child`,`
 padding-top: var(--n-padding-bottom);
 `)]),a(`content-scrollbar`,`
 display: flex;
 flex-direction: column;
 `,[r(`>`,[T(`scrollbar-container`,[r(`>`,[Y])])]),r(`&:first-child >`,[T(`scrollbar-container`,[r(`>`,[T(`card-content`,`
 padding-top: var(--n-padding-bottom);
 `)])])])]),a(`footer`,`
 box-sizing: border-box;
 padding: 0 var(--n-padding-left) var(--n-padding-bottom) var(--n-padding-left);
 font-size: var(--n-font-size);
 `,[r(`&:first-child`,`
 padding-top: var(--n-padding-bottom);
 `)]),a(`action`,`
 background-color: var(--n-action-color);
 padding: var(--n-padding-bottom) var(--n-padding-left);
 border-bottom-left-radius: var(--n-border-radius);
 border-bottom-right-radius: var(--n-border-radius);
 `)]),T(`card-cover`,`
 overflow: hidden;
 width: 100%;
 border-radius: var(--n-border-radius) var(--n-border-radius) 0 0;
 `,[r(`img`,`
 display: block;
 width: 100%;
 `)]),i(`bordered`,`
 border: 1px solid var(--n-border-color);
 `,[r(`&:target`,`border-color: var(--n-color-target);`)]),i(`action-segmented`,[r(`>`,[a(`action`,[r(`&:not(:first-child)`,`
 border-top: 1px solid var(--n-border-color);
 `)])])]),i(`content-segmented, content-soft-segmented`,[r(`>`,[T(`card-content`,`
 transition: border-color 0.3s var(--n-bezier);
 `,[r(`&:not(:first-child)`,`
 border-top: 1px solid var(--n-border-color);
 `)]),a(`content-scrollbar`,`
 transition: border-color 0.3s var(--n-bezier);
 `,[r(`&:not(:first-child)`,`
 border-top: 1px solid var(--n-border-color);
 `)])])]),i(`footer-segmented, footer-soft-segmented`,[r(`>`,[a(`footer`,`
 transition: border-color 0.3s var(--n-bezier);
 `,[r(`&:not(:first-child)`,`
 border-top: 1px solid var(--n-border-color);
 `)])])]),i(`embedded`,`
 background-color: var(--n-color-embedded);
 `)]),e(T(`card`,`
 background: var(--n-color-modal);
 `,[i(`embedded`,`
 background-color: var(--n-color-embedded-modal);
 `)])),h(T(`card`,`
 background: var(--n-color-popover);
 `,[i(`embedded`,`
 background-color: var(--n-color-embedded-popover);
 `)]))]),X={title:[String,Function],contentClass:String,contentStyle:[Object,String],contentScrollable:Boolean,headerClass:String,headerStyle:[Object,String],headerExtraClass:String,headerExtraStyle:[Object,String],footerClass:String,footerStyle:[Object,String],embedded:Boolean,segmented:{type:[Boolean,Object],default:!1},size:String,bordered:{type:Boolean,default:!0},closable:Boolean,hoverable:Boolean,role:String,onClose:[Function,Array],tag:{type:String,default:`div`},cover:Function,content:[String,Function],footer:Function,action:Function,headerExtra:Function,closeFocusable:Boolean},de=U(X),Z=Object.assign(Object.assign({},f.props),X),fe=C({name:`Card`,props:Z,slots:Object,setup(e){let n=()=>{let{onClose:t}=e;t&&d(t)},{inlineThemeDisabled:r,mergedClsPrefixRef:i,mergedRtlRef:a,mergedComponentPropsRef:o}=t(e),s=f(`Card`,`-card`,ue,J,e,i),c=D(`Card`,a,i),l=b(()=>e.size||o?.value?.Card?.size||`medium`),u=b(()=>{let e=l.value,{self:{color:t,colorModal:n,colorTarget:r,textColor:i,titleTextColor:a,titleFontWeight:o,borderColor:c,actionColor:u,borderRadius:d,lineHeight:f,closeIconColor:p,closeIconColorHover:m,closeIconColorPressed:h,closeColorHover:_,closeColorPressed:v,closeBorderRadius:y,closeIconSize:b,closeSize:x,boxShadow:S,colorPopover:C,colorEmbedded:w,colorEmbeddedModal:T,colorEmbeddedPopover:E,[g(`padding`,e)]:D,[g(`fontSize`,e)]:O,[g(`titleFontSize`,e)]:A},common:{cubicBezierEaseInOut:j}}=s.value,{top:M,left:N,bottom:P}=k(D);return{"--n-bezier":j,"--n-border-radius":d,"--n-color":t,"--n-color-modal":n,"--n-color-popover":C,"--n-color-embedded":w,"--n-color-embedded-modal":T,"--n-color-embedded-popover":E,"--n-color-target":r,"--n-text-color":i,"--n-line-height":f,"--n-action-color":u,"--n-title-text-color":a,"--n-title-font-weight":o,"--n-close-icon-color":p,"--n-close-icon-color-hover":m,"--n-close-icon-color-pressed":h,"--n-close-color-hover":_,"--n-close-color-pressed":v,"--n-border-color":c,"--n-box-shadow":S,"--n-padding-top":M,"--n-padding-bottom":P,"--n-padding-left":N,"--n-font-size":O,"--n-title-font-size":A,"--n-close-size":x,"--n-close-icon-size":b,"--n-close-border-radius":y}}),p=r?E(`card`,b(()=>l.value[0]),u,e):void 0;return{rtlEnabled:c,mergedClsPrefix:i,mergedTheme:s,handleCloseClick:n,cssVars:r?void 0:u,themeClass:p?.themeClass,onRender:p?.onRender}},render(){let{segmented:e,bordered:t,hoverable:n,mergedClsPrefix:r,rtlEnabled:i,onRender:a,embedded:o,tag:s,$slots:c}=this;return a?.(),x(s,{class:[`${r}-card`,this.themeClass,o&&`${r}-card--embedded`,{[`${r}-card--rtl`]:i,[`${r}-card--content-scrollable`]:this.contentScrollable,[`${r}-card--content${typeof e!=`boolean`&&e.content===`soft`?`-soft`:``}-segmented`]:e===!0||e!==!1&&e.content,[`${r}-card--footer${typeof e!=`boolean`&&e.footer===`soft`?`-soft`:``}-segmented`]:e===!0||e!==!1&&e.footer,[`${r}-card--action-segmented`]:e===!0||e!==!1&&e.action,[`${r}-card--bordered`]:t,[`${r}-card--hoverable`]:n}],style:this.cssVars,role:this.role},y(c.cover,e=>{let t=this.cover?l([this.cover()]):e;return t&&x(`div`,{class:`${r}-card-cover`,role:`none`},t)}),y(c.header,e=>{let{title:t}=this,n=t?l(typeof t==`function`?[t()]:[t]):e;return n||this.closable?x(`div`,{class:[`${r}-card-header`,this.headerClass],style:this.headerStyle,role:`heading`},x(`div`,{class:`${r}-card-header__main`,role:`heading`},n),y(c[`header-extra`],e=>{let t=this.headerExtra?l([this.headerExtra()]):e;return t&&x(`div`,{class:[`${r}-card-header__extra`,this.headerExtraClass],style:this.headerExtraStyle},t)}),this.closable&&x(A,{clsPrefix:r,class:`${r}-card-header__close`,onClick:this.handleCloseClick,focusable:this.closeFocusable,absolute:!0})):null}),y(c.default,e=>{let{content:t}=this,n=t?l(typeof t==`function`?[t()]:[t]):e;return n?this.contentScrollable?x(K,{class:`${r}-card__content-scrollbar`,contentClass:[`${r}-card-content`,this.contentClass],contentStyle:this.contentStyle},n):x(`div`,{class:[`${r}-card-content`,this.contentClass],style:this.contentStyle,role:`none`},n):null}),y(c.footer,e=>{let t=this.footer?l([this.footer()]):e;return t&&x(`div`,{class:[`${r}-card__footer`,this.footerClass],style:this.footerStyle,role:`none`},t)}),y(c.action,e=>{let t=this.action?l([this.action()]):e;return t&&x(`div`,{class:`${r}-card__action`,role:`none`},t)}))}});export{J as a,ce as c,W as d,U as f,P as g,B as h,Z as i,oe as l,V as m,de as n,q as o,re as p,X as r,K as s,fe as t,G as u};