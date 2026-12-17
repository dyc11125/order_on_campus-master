import{At as e,Dn as t,Dt as n,Et as r,Ft as i,H as a,K as o,Nt as s,Ot as c,Pt as l,Q as u,U as d,X as f,Zt as p,_n as m,an as h,c as g,fn as _,gn as v,i as y,jt as b,mn as x,qt as S,sn as C,un as w,zn as T,zt as E}from"./Icon-BaOgADwG.js";import{t as D}from"./use-rtl-CAShuyw1.js";import{i as O,l as k,n as A,s as j,t as M,u as N}from"./fade-in.cssr-C-MPL0VG.js";function P(e){return e.composedPath()[0]||null}function F(e){return e.composedPath()[0]}var I={mousemoveoutside:new WeakMap,clickoutside:new WeakMap};function L(e,t,n){if(e===`mousemoveoutside`){let e=e=>{t.contains(F(e))||n(e)};return{mousemove:e,touchstart:e}}else if(e===`clickoutside`){let e=!1,r=n=>{e=!t.contains(F(n))},i=r=>{e&&(t.contains(F(r))||n(r))};return{mousedown:r,mouseup:i,touchstart:r,touchend:i}}return console.error(`[evtd/create-trap-handler]: name \`${e}\` is invalid. This could be a bug of evtd.`),{}}function R(e,t,n){let r=I[e],i=r.get(t);i===void 0&&r.set(t,i=new WeakMap);let a=i.get(n);return a===void 0&&i.set(n,a=L(e,t,n)),a}function z(e,t,n,r){if(e===`mousemoveoutside`||e===`clickoutside`){let i=R(e,t,n);return Object.keys(i).forEach(e=>{V(e,document,i[e],r)}),!0}return!1}function ee(e,t,n,r){if(e===`mousemoveoutside`||e===`clickoutside`){let i=R(e,t,n);return Object.keys(i).forEach(e=>{H(e,document,i[e],r)}),!0}return!1}function B(){if(typeof window>`u`)return{on:()=>{},off:()=>{}};let e=new WeakMap,t=new WeakMap;function n(){e.set(this,!0)}function r(){e.set(this,!0),t.set(this,!0)}function i(e,t,n){let r=e[t];return e[t]=function(){return n.apply(e,arguments),r.apply(e,arguments)},e}function a(e,t){e[t]=Event.prototype[t]}let o=new WeakMap,s=Object.getOwnPropertyDescriptor(Event.prototype,`currentTarget`);function c(){return o.get(this)??null}function l(e,t){s!==void 0&&Object.defineProperty(e,"currentTarget",{configurable:!0,enumerable:!0,get:t??s.get})}let u={bubble:{},capture:{}},d={};function f(){let s=function(s){let{type:d,eventPhase:f,bubbles:p}=s,m=F(s);if(f===2)return;let h=f===1?`capture`:`bubble`,g=m,_=[];for(;g===null&&(g=window),_.push(g),g!==window;)g=g.parentNode||null;let v=u.capture[d],y=u.bubble[d];if(i(s,`stopPropagation`,n),i(s,`stopImmediatePropagation`,r),l(s,c),h===`capture`){if(v===void 0)return;for(let n=_.length-1;n>=0&&!e.has(s);--n){let e=_[n],r=v.get(e);if(r!==void 0){o.set(s,e);for(let e of r){if(t.has(s))break;e(s)}}if(n===0&&!p&&y!==void 0){let n=y.get(e);if(n!==void 0)for(let e of n){if(t.has(s))break;e(s)}}}}else if(h===`bubble`){if(y===void 0)return;for(let n=0;n<_.length&&!e.has(s);++n){let e=_[n],r=y.get(e);if(r!==void 0){o.set(s,e);for(let e of r){if(t.has(s))break;e(s)}}}}a(s,`stopPropagation`),a(s,`stopImmediatePropagation`),l(s)};return s.displayName=`evtdUnifiedHandler`,s}function p(){let e=function(e){let{type:t,eventPhase:n}=e;if(n!==2)return;let r=d[t];r!==void 0&&r.forEach(t=>t(e))};return e.displayName=`evtdUnifiedWindowEventHandler`,e}let m=f(),h=p();function g(e,t){let n=u[e];return n[t]===void 0&&(n[t]=new Map,window.addEventListener(t,m,e===`capture`)),n[t]}function _(e){return d[e]===void 0&&(d[e]=new Set,window.addEventListener(e,h)),d[e]}function v(e,t){let n=e.get(t);return n===void 0&&e.set(t,n=new Set),n}function y(e,t,n,r){let i=u[t][n];if(i!==void 0){let t=i.get(e);if(t!==void 0&&t.has(r))return!0}return!1}function b(e,t){let n=d[e];return!!(n!==void 0&&n.has(t))}function x(e,t,n,r){let i;if(i=typeof r==`object`&&r.once===!0?a=>{S(e,t,i,r),n(a)}:n,z(e,t,i,r))return;let a=v(g(r===!0||typeof r==`object`&&r.capture===!0?`capture`:`bubble`,e),t);if(a.has(i)||a.add(i),t===window){let t=_(e);t.has(i)||t.add(i)}}function S(e,t,n,r){if(ee(e,t,n,r))return;let i=r===!0||typeof r==`object`&&r.capture===!0,a=i?`capture`:`bubble`,o=g(a,e),s=v(o,t);if(t===window&&!y(t,i?`bubble`:`capture`,e,n)&&b(e,n)){let t=d[e];t.delete(n),t.size===0&&(window.removeEventListener(e,h),d[e]=void 0)}s.has(n)&&s.delete(n),s.size===0&&o.delete(t),o.size===0&&(window.removeEventListener(e,m,a===`capture`),u[a][e]=void 0)}return{on:x,off:S}}var{on:V,off:H}=B(),U=(typeof window>`u`?!1:/iPad|iPhone|iPod/.test(navigator.platform)||navigator.platform===`MacIntel`&&navigator.maxTouchPoints>1)&&!window.MSStream;function te(){return U}function ne(e){let t={isDeactivated:!1},n=!1;return _(()=>{if(t.isDeactivated=!1,!n){n=!0;return}e()}),v(()=>{t.isDeactivated=!0,n||=!0}),t}function re(e){let{left:t,right:n,top:r,bottom:i}=k(e);return`${r} ${t} ${i} ${n}`}function ie(e){return Object.keys(e)}var W=h({render(){var e;return(e=this.$slots).default?.call(e)}}),ae={railInsetHorizontalBottom:`auto 2px 4px 2px`,railInsetHorizontalTop:`4px 2px auto 2px`,railInsetVerticalRight:`2px 4px 2px auto`,railInsetVerticalLeft:`2px auto 2px 4px`,railColor:`transparent`};function G(e){let{scrollbarColor:t,scrollbarColorHover:n,scrollbarHeight:r,scrollbarWidth:i,scrollbarBorderRadius:a}=e;return Object.assign(Object.assign({},ae),{height:r,width:i,borderRadius:a,color:t,colorHover:n})}var oe={name:`Scrollbar`,common:y,self:G},se=c(`scrollbar`,`
 overflow: hidden;
 position: relative;
 z-index: auto;
 height: 100%;
 width: 100%;
`,[n(`>`,[c(`scrollbar-container`,`
 width: 100%;
 overflow: scroll;
 height: 100%;
 min-height: inherit;
 max-height: inherit;
 scrollbar-width: none;
 `,[n(`&::-webkit-scrollbar, &::-webkit-scrollbar-track-piece, &::-webkit-scrollbar-thumb`,`
 width: 0;
 height: 0;
 display: none;
 `),n(`>`,[c(`scrollbar-content`,`
 box-sizing: border-box;
 min-width: 100%;
 `)])])]),n(`>, +`,[c(`scrollbar-rail`,`
 position: absolute;
 pointer-events: none;
 user-select: none;
 background: var(--n-scrollbar-rail-color);
 -webkit-user-select: none;
 `,[b(`horizontal`,`
 height: var(--n-scrollbar-height);
 `,[n(`>`,[e(`scrollbar`,`
 height: var(--n-scrollbar-height);
 border-radius: var(--n-scrollbar-border-radius);
 right: 0;
 `)])]),b(`horizontal--top`,`
 top: var(--n-scrollbar-rail-top-horizontal-top); 
 right: var(--n-scrollbar-rail-right-horizontal-top); 
 bottom: var(--n-scrollbar-rail-bottom-horizontal-top); 
 left: var(--n-scrollbar-rail-left-horizontal-top); 
 `),b(`horizontal--bottom`,`
 top: var(--n-scrollbar-rail-top-horizontal-bottom); 
 right: var(--n-scrollbar-rail-right-horizontal-bottom); 
 bottom: var(--n-scrollbar-rail-bottom-horizontal-bottom); 
 left: var(--n-scrollbar-rail-left-horizontal-bottom); 
 `),b(`vertical`,`
 width: var(--n-scrollbar-width);
 `,[n(`>`,[e(`scrollbar`,`
 width: var(--n-scrollbar-width);
 border-radius: var(--n-scrollbar-border-radius);
 bottom: 0;
 `)])]),b(`vertical--left`,`
 top: var(--n-scrollbar-rail-top-vertical-left); 
 right: var(--n-scrollbar-rail-right-vertical-left); 
 bottom: var(--n-scrollbar-rail-bottom-vertical-left); 
 left: var(--n-scrollbar-rail-left-vertical-left); 
 `),b(`vertical--right`,`
 top: var(--n-scrollbar-rail-top-vertical-right); 
 right: var(--n-scrollbar-rail-right-vertical-right); 
 bottom: var(--n-scrollbar-rail-bottom-vertical-right); 
 left: var(--n-scrollbar-rail-left-vertical-right); 
 `),b(`disabled`,[n(`>`,[e(`scrollbar`,`pointer-events: none;`)])]),n(`>`,[e(`scrollbar`,`
 z-index: 1;
 position: absolute;
 cursor: pointer;
 pointer-events: all;
 background-color: var(--n-scrollbar-color);
 transition: background-color .2s var(--n-scrollbar-bezier);
 `,[M(),n(`&:hover`,`background-color: var(--n-scrollbar-color-hover);`)])])])])]),K=h({name:`Scrollbar`,props:Object.assign(Object.assign({},g.props),{duration:{type:Number,default:0},scrollable:{type:Boolean,default:!0},xScrollable:Boolean,trigger:{type:String,default:`hover`},useUnifiedContainer:Boolean,triggerDisplayManually:Boolean,container:Function,content:Function,containerClass:String,containerStyle:[String,Object],contentClass:[String,Array],contentStyle:[String,Object],horizontalRailStyle:[String,Object],verticalRailStyle:[String,Object],onScroll:Function,onWheel:Function,onResize:Function,internalOnUpdateScrollLeft:Function,internalHoistYRail:Boolean,internalExposeWidthCssVar:Boolean,yPlacement:{type:String,default:`right`},xPlacement:{type:String,default:`bottom`}}),inheritAttrs:!1,setup(e){let{mergedClsPrefixRef:n,inlineThemeDisabled:r,mergedRtlRef:i}=d(e),o=D(`Scrollbar`,i,n),s=T(null),c=T(null),l=T(null),u=T(null),f=T(null),h=T(null),_=T(null),v=T(null),y=T(null),b=T(null),S=T(null),C=T(0),w=T(0),E=T(!1),O=T(!1),A=!1,M=!1,N,F,I=0,L=0,R=0,z=0,ee=te(),B=g(`Scrollbar`,`-scrollbar`,se,oe,e,n),U=p(()=>{let{value:e}=v,{value:t}=h,{value:n}=b;return e===null||t===null||n===null?0:Math.min(e,n*e/t+j(B.value.self.width)*1.5)}),ie=p(()=>`${U.value}px`),W=p(()=>{let{value:e}=y,{value:t}=_,{value:n}=S;return e===null||t===null||n===null?0:n*e/t+j(B.value.self.height)*1.5}),ae=p(()=>`${W.value}px`),G=p(()=>{let{value:e}=v,{value:t}=C,{value:n}=h,{value:r}=b;if(e===null||n===null||r===null)return 0;{let i=n-e;return i?t/i*(r-U.value):0}}),K=p(()=>`${G.value}px`),ce=p(()=>{let{value:e}=y,{value:t}=w,{value:n}=_,{value:r}=S;if(e===null||n===null||r===null)return 0;{let i=n-e;return i?t/i*(r-W.value):0}}),le=p(()=>`${ce.value}px`),q=p(()=>{let{value:e}=v,{value:t}=h;return e!==null&&t!==null&&t>e}),J=p(()=>{let{value:e}=y,{value:t}=_;return e!==null&&t!==null&&t>e}),Y=p(()=>{let{trigger:t}=e;return t===`none`||E.value}),ue=p(()=>{let{trigger:t}=e;return t===`none`||O.value}),X=p(()=>{let{container:t}=e;return t?t():c.value}),de=p(()=>{let{content:t}=e;return t?t():l.value}),Z=(t,n)=>{if(!e.scrollable)return;if(typeof t==`number`){Q(t,n??0,0,!1,`auto`);return}let{left:r,top:i,index:a,elSize:o,position:s,behavior:c,el:l,debounce:u=!0}=t;(r!==void 0||i!==void 0)&&Q(r??0,i??0,0,!1,c),l===void 0?a!==void 0&&o!==void 0?Q(0,a*o,o,u,c):s===`bottom`?Q(0,2**53-1,0,!1,c):s===`top`&&Q(0,0,0,!1,c):Q(0,l.offsetTop,l.offsetHeight,u,c)},fe=ne(()=>{e.container||Z({top:C.value,left:w.value})}),pe=()=>{fe.isDeactivated||$()},me=t=>{if(fe.isDeactivated)return;let{onResize:n}=e;n&&n(t),$()},he=(t,n)=>{if(!e.scrollable)return;let{value:r}=X;r&&(typeof t==`object`?r.scrollBy(t):r.scrollBy(t,n||0))};function Q(e,t,n,r,i){let{value:a}=X;if(a){if(r){let{scrollTop:r,offsetHeight:o}=a;if(t>r){t+n<=r+o||a.scrollTo({left:e,top:t+n-o,behavior:i});return}}a.scrollTo({left:e,top:t,behavior:i})}}function ge(){xe(),Se(),$()}function _e(){ve()}function ve(){ye(),be()}function ye(){F!==void 0&&window.clearTimeout(F),F=window.setTimeout(()=>{O.value=!1},e.duration)}function be(){N!==void 0&&window.clearTimeout(N),N=window.setTimeout(()=>{E.value=!1},e.duration)}function xe(){N!==void 0&&window.clearTimeout(N),E.value=!0}function Se(){F!==void 0&&window.clearTimeout(F),O.value=!0}function Ce(t){let{onScroll:n}=e;n&&n(t),we()}function we(){let{value:e}=X;e&&(C.value=e.scrollTop,w.value=e.scrollLeft*(o?.value?-1:1))}function Te(){let{value:e}=de;e&&(h.value=e.offsetHeight,_.value=e.offsetWidth);let{value:t}=X;t&&(v.value=t.offsetHeight,y.value=t.offsetWidth);let{value:n}=f,{value:r}=u;n&&(S.value=n.offsetWidth),r&&(b.value=r.offsetHeight)}function Ee(){let{value:e}=X;e&&(C.value=e.scrollTop,w.value=e.scrollLeft*(o?.value?-1:1),v.value=e.offsetHeight,y.value=e.offsetWidth,h.value=e.scrollHeight,_.value=e.scrollWidth);let{value:t}=f,{value:n}=u;t&&(S.value=t.offsetWidth),n&&(b.value=n.offsetHeight)}function $(){e.scrollable&&(e.useUnifiedContainer?Ee():(Te(),we()))}function De(e){return!s.value?.contains(P(e))}function Oe(e){e.preventDefault(),e.stopPropagation(),M=!0,V(`mousemove`,window,ke,!0),V(`mouseup`,window,Ae,!0),L=w.value,R=o?.value?window.innerWidth-e.clientX:e.clientX}function ke(t){if(!M)return;N!==void 0&&window.clearTimeout(N),F!==void 0&&window.clearTimeout(F);let{value:n}=y,{value:r}=_,{value:i}=W;if(n===null||r===null)return;let a=(o?.value?window.innerWidth-t.clientX-R:t.clientX-R)*(r-n)/(n-i),s=r-n,c=L+a;c=Math.min(s,c),c=Math.max(c,0);let{value:l}=X;if(l){l.scrollLeft=c*(o?.value?-1:1);let{internalOnUpdateScrollLeft:t}=e;t&&t(c)}}function Ae(e){e.preventDefault(),e.stopPropagation(),H(`mousemove`,window,ke,!0),H(`mouseup`,window,Ae,!0),M=!1,$(),De(e)&&ve()}function je(e){e.preventDefault(),e.stopPropagation(),A=!0,V(`mousemove`,window,Me,!0),V(`mouseup`,window,Ne,!0),I=C.value,z=e.clientY}function Me(e){if(!A)return;N!==void 0&&window.clearTimeout(N),F!==void 0&&window.clearTimeout(F);let{value:t}=v,{value:n}=h,{value:r}=U;if(t===null||n===null)return;let i=(e.clientY-z)*(n-t)/(t-r),a=n-t,o=I+i;o=Math.min(a,o),o=Math.max(o,0);let{value:s}=X;s&&(s.scrollTop=o)}function Ne(e){e.preventDefault(),e.stopPropagation(),H(`mousemove`,window,Me,!0),H(`mouseup`,window,Ne,!0),A=!1,$(),De(e)&&ve()}t(()=>{let{value:e}=J,{value:t}=q,{value:r}=n,{value:i}=f,{value:a}=u;i&&(e?i.classList.remove(`${r}-scrollbar-rail--disabled`):i.classList.add(`${r}-scrollbar-rail--disabled`)),a&&(t?a.classList.remove(`${r}-scrollbar-rail--disabled`):a.classList.add(`${r}-scrollbar-rail--disabled`))}),m(()=>{e.container||$()}),x(()=>{N!==void 0&&window.clearTimeout(N),F!==void 0&&window.clearTimeout(F),H(`mousemove`,window,Me,!0),H(`mouseup`,window,Ne,!0)});let Pe=p(()=>{let{common:{cubicBezierEaseInOut:e},self:{color:t,colorHover:n,height:r,width:i,borderRadius:a,railInsetHorizontalTop:s,railInsetHorizontalBottom:c,railInsetVerticalRight:l,railInsetVerticalLeft:u,railColor:d}}=B.value,{top:f,right:p,bottom:m,left:h}=k(s),{top:g,right:_,bottom:v,left:y}=k(c),{top:b,right:x,bottom:S,left:C}=k(o?.value?re(l):l),{top:w,right:T,bottom:E,left:D}=k(o?.value?re(u):u);return{"--n-scrollbar-bezier":e,"--n-scrollbar-color":t,"--n-scrollbar-color-hover":n,"--n-scrollbar-border-radius":a,"--n-scrollbar-width":i,"--n-scrollbar-height":r,"--n-scrollbar-rail-top-horizontal-top":f,"--n-scrollbar-rail-right-horizontal-top":p,"--n-scrollbar-rail-bottom-horizontal-top":m,"--n-scrollbar-rail-left-horizontal-top":h,"--n-scrollbar-rail-top-horizontal-bottom":g,"--n-scrollbar-rail-right-horizontal-bottom":_,"--n-scrollbar-rail-bottom-horizontal-bottom":v,"--n-scrollbar-rail-left-horizontal-bottom":y,"--n-scrollbar-rail-top-vertical-right":b,"--n-scrollbar-rail-right-vertical-right":x,"--n-scrollbar-rail-bottom-vertical-right":S,"--n-scrollbar-rail-left-vertical-right":C,"--n-scrollbar-rail-top-vertical-left":w,"--n-scrollbar-rail-right-vertical-left":T,"--n-scrollbar-rail-bottom-vertical-left":E,"--n-scrollbar-rail-left-vertical-left":D,"--n-scrollbar-rail-color":d}}),Fe=r?a(`scrollbar`,void 0,Pe,e):void 0;return Object.assign(Object.assign({},{scrollTo:Z,scrollBy:he,sync:$,syncUnifiedContainer:Ee,handleMouseEnterWrapper:ge,handleMouseLeaveWrapper:_e}),{mergedClsPrefix:n,rtlEnabled:o,containerScrollTop:C,wrapperRef:s,containerRef:c,contentRef:l,yRailRef:u,xRailRef:f,needYBar:q,needXBar:J,yBarSizePx:ie,xBarSizePx:ae,yBarTopPx:K,xBarLeftPx:le,isShowXBar:Y,isShowYBar:ue,isIos:ee,handleScroll:Ce,handleContentResize:pe,handleContainerResize:me,handleYScrollMouseDown:je,handleXScrollMouseDown:Oe,containerWidth:y,cssVars:r?void 0:Pe,themeClass:Fe?.themeClass,onRender:Fe?.onRender})},render(){let{$slots:e,mergedClsPrefix:t,triggerDisplayManually:n,rtlEnabled:r,internalHoistYRail:i,yPlacement:a,xPlacement:o,xScrollable:s}=this;if(!this.scrollable)return e.default?.call(e);let c=this.trigger===`none`,l=(e,n)=>C(`div`,{ref:`yRailRef`,class:[`${t}-scrollbar-rail`,`${t}-scrollbar-rail--vertical`,`${t}-scrollbar-rail--vertical--${a}`,e],"data-scrollbar-rail":!0,style:[n||``,this.verticalRailStyle],"aria-hidden":!0},C(c?W:E,c?null:{name:`fade-in-transition`},{default:()=>this.needYBar&&this.isShowYBar&&!this.isIos?C(`div`,{class:`${t}-scrollbar-rail__scrollbar`,style:{height:this.yBarSizePx,top:this.yBarTopPx},onMousedown:this.handleYScrollMouseDown}):null})),u=()=>{var a;return(a=this.onRender)==null||a.call(this),C(`div`,w(this.$attrs,{role:`none`,ref:`wrapperRef`,class:[`${t}-scrollbar`,this.themeClass,r&&`${t}-scrollbar--rtl`],style:this.cssVars,onMouseenter:n?void 0:this.handleMouseEnterWrapper,onMouseleave:n?void 0:this.handleMouseLeaveWrapper}),[this.container?e.default?.call(e):C(`div`,{role:`none`,ref:`containerRef`,class:[`${t}-scrollbar-container`,this.containerClass],style:[this.containerStyle,this.internalExposeWidthCssVar?{"--n-scrollbar-current-width":N(this.containerWidth)}:void 0],onScroll:this.handleScroll,onWheel:this.onWheel},C(O,{onResize:this.handleContentResize},{default:()=>C(`div`,{ref:`contentRef`,role:`none`,style:[{width:this.xScrollable?`fit-content`:null},this.contentStyle],class:[`${t}-scrollbar-content`,this.contentClass]},e)})),i?null:l(void 0,void 0),s&&C(`div`,{ref:`xRailRef`,class:[`${t}-scrollbar-rail`,`${t}-scrollbar-rail--horizontal`,`${t}-scrollbar-rail--horizontal--${o}`],style:this.horizontalRailStyle,"data-scrollbar-rail":!0,"aria-hidden":!0},C(c?W:E,c?null:{name:`fade-in-transition`},{default:()=>this.needXBar&&this.isShowXBar&&!this.isIos?C(`div`,{class:`${t}-scrollbar-rail__scrollbar`,style:{width:this.xBarSizePx,right:r?this.xBarLeftPx:void 0,left:r?void 0:this.xBarLeftPx},onMousedown:this.handleXScrollMouseDown}):null}))])},d=this.container?u():C(O,{onResize:this.handleContainerResize},{default:u});return i?C(S,null,d,l(this.themeClass,this.cssVars)):d}}),ce=K,le={paddingSmall:`12px 16px 12px`,paddingMedium:`19px 24px 20px`,paddingLarge:`23px 32px 24px`,paddingHuge:`27px 40px 28px`,titleFontSizeSmall:`16px`,titleFontSizeMedium:`18px`,titleFontSizeLarge:`18px`,titleFontSizeHuge:`18px`,closeIconSize:`18px`,closeSize:`22px`};function q(e){let{primaryColor:t,borderRadius:n,lineHeight:r,fontSize:i,cardColor:a,textColor2:o,textColor1:s,dividerColor:c,fontWeightStrong:l,closeIconColor:u,closeIconColorHover:d,closeIconColorPressed:f,closeColorHover:p,closeColorPressed:m,modalColor:h,boxShadow1:g,popoverColor:_,actionColor:v}=e;return Object.assign(Object.assign({},le),{lineHeight:r,color:a,colorModal:h,colorPopover:_,colorTarget:t,colorEmbedded:v,colorEmbeddedModal:v,colorEmbeddedPopover:v,textColor:o,titleTextColor:s,borderColor:c,actionColor:v,titleFontWeight:l,closeColorHover:p,closeColorPressed:m,closeBorderRadius:n,closeIconColor:u,closeIconColorHover:d,closeIconColorPressed:f,fontSizeSmall:i,fontSizeMedium:i,fontSizeLarge:i,fontSizeHuge:i,boxShadow:g,borderRadius:n})}var J={name:`Card`,common:y,self:q},Y=c(`card-content`,`
 flex: 1;
 min-width: 0;
 box-sizing: border-box;
 padding: 0 var(--n-padding-left) var(--n-padding-bottom) var(--n-padding-left);
 font-size: var(--n-font-size);
`),ue=n([c(`card`,`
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
 `,[r({background:`var(--n-color-modal)`}),b(`hoverable`,[n(`&:hover`,`box-shadow: var(--n-box-shadow);`)]),b(`content-segmented`,[n(`>`,[c(`card-content`,`
 padding-top: var(--n-padding-bottom);
 `),e(`content-scrollbar`,[n(`>`,[c(`scrollbar-container`,[n(`>`,[c(`card-content`,`
 padding-top: var(--n-padding-bottom);
 `)])])])])])]),b(`content-soft-segmented`,[n(`>`,[c(`card-content`,`
 margin: 0 var(--n-padding-left);
 padding: var(--n-padding-bottom) 0;
 `),e(`content-scrollbar`,[n(`>`,[c(`scrollbar-container`,[n(`>`,[c(`card-content`,`
 margin: 0 var(--n-padding-left);
 padding: var(--n-padding-bottom) 0;
 `)])])])])])]),b(`footer-segmented`,[n(`>`,[e(`footer`,`
 padding-top: var(--n-padding-bottom);
 `)])]),b(`footer-soft-segmented`,[n(`>`,[e(`footer`,`
 padding: var(--n-padding-bottom) 0;
 margin: 0 var(--n-padding-left);
 `)])]),n(`>`,[c(`card-header`,`
 box-sizing: border-box;
 display: flex;
 align-items: center;
 font-size: var(--n-title-font-size);
 padding:
 var(--n-padding-top)
 var(--n-padding-left)
 var(--n-padding-bottom)
 var(--n-padding-left);
 `,[e(`main`,`
 font-weight: var(--n-title-font-weight);
 transition: color .3s var(--n-bezier);
 flex: 1;
 min-width: 0;
 color: var(--n-title-text-color);
 `),e(`extra`,`
 display: flex;
 align-items: center;
 font-size: var(--n-font-size);
 font-weight: 400;
 transition: color .3s var(--n-bezier);
 color: var(--n-text-color);
 `),e(`close`,`
 margin: 0 0 0 8px;
 transition:
 background-color .3s var(--n-bezier),
 color .3s var(--n-bezier);
 `)]),e(`action`,`
 box-sizing: border-box;
 transition:
 background-color .3s var(--n-bezier),
 border-color .3s var(--n-bezier);
 background-clip: padding-box;
 background-color: var(--n-action-color);
 `),Y,c(`card-content`,[n(`&:first-child`,`
 padding-top: var(--n-padding-bottom);
 `)]),e(`content-scrollbar`,`
 display: flex;
 flex-direction: column;
 `,[n(`>`,[c(`scrollbar-container`,[n(`>`,[Y])])]),n(`&:first-child >`,[c(`scrollbar-container`,[n(`>`,[c(`card-content`,`
 padding-top: var(--n-padding-bottom);
 `)])])])]),e(`footer`,`
 box-sizing: border-box;
 padding: 0 var(--n-padding-left) var(--n-padding-bottom) var(--n-padding-left);
 font-size: var(--n-font-size);
 `,[n(`&:first-child`,`
 padding-top: var(--n-padding-bottom);
 `)]),e(`action`,`
 background-color: var(--n-action-color);
 padding: var(--n-padding-bottom) var(--n-padding-left);
 border-bottom-left-radius: var(--n-border-radius);
 border-bottom-right-radius: var(--n-border-radius);
 `)]),c(`card-cover`,`
 overflow: hidden;
 width: 100%;
 border-radius: var(--n-border-radius) var(--n-border-radius) 0 0;
 `,[n(`img`,`
 display: block;
 width: 100%;
 `)]),b(`bordered`,`
 border: 1px solid var(--n-border-color);
 `,[n(`&:target`,`border-color: var(--n-color-target);`)]),b(`action-segmented`,[n(`>`,[e(`action`,[n(`&:not(:first-child)`,`
 border-top: 1px solid var(--n-border-color);
 `)])])]),b(`content-segmented, content-soft-segmented`,[n(`>`,[c(`card-content`,`
 transition: border-color 0.3s var(--n-bezier);
 `,[n(`&:not(:first-child)`,`
 border-top: 1px solid var(--n-border-color);
 `)]),e(`content-scrollbar`,`
 transition: border-color 0.3s var(--n-bezier);
 `,[n(`&:not(:first-child)`,`
 border-top: 1px solid var(--n-border-color);
 `)])])]),b(`footer-segmented, footer-soft-segmented`,[n(`>`,[e(`footer`,`
 transition: border-color 0.3s var(--n-bezier);
 `,[n(`&:not(:first-child)`,`
 border-top: 1px solid var(--n-border-color);
 `)])])]),b(`embedded`,`
 background-color: var(--n-color-embedded);
 `)]),l(c(`card`,`
 background: var(--n-color-modal);
 `,[b(`embedded`,`
 background-color: var(--n-color-embedded-modal);
 `)])),i(c(`card`,`
 background: var(--n-color-popover);
 `,[b(`embedded`,`
 background-color: var(--n-color-embedded-popover);
 `)]))]),X={title:[String,Function],contentClass:String,contentStyle:[Object,String],contentScrollable:Boolean,headerClass:String,headerStyle:[Object,String],headerExtraClass:String,headerExtraStyle:[Object,String],footerClass:String,footerStyle:[Object,String],embedded:Boolean,segmented:{type:[Boolean,Object],default:!1},size:String,bordered:{type:Boolean,default:!0},closable:Boolean,hoverable:Boolean,role:String,onClose:[Function,Array],tag:{type:String,default:`div`},cover:Function,content:[String,Function],footer:Function,action:Function,headerExtra:Function,closeFocusable:Boolean},de=ie(X),Z=Object.assign(Object.assign({},g.props),X),fe=h({name:`Card`,props:Z,slots:Object,setup(e){let t=()=>{let{onClose:t}=e;t&&u(t)},{inlineThemeDisabled:n,mergedClsPrefixRef:r,mergedRtlRef:i,mergedComponentPropsRef:o}=d(e),c=g(`Card`,`-card`,ue,J,e,r),l=D(`Card`,i,r),f=p(()=>e.size||o?.value?.Card?.size||`medium`),m=p(()=>{let e=f.value,{self:{color:t,colorModal:n,colorTarget:r,textColor:i,titleTextColor:a,titleFontWeight:o,borderColor:l,actionColor:u,borderRadius:d,lineHeight:p,closeIconColor:m,closeIconColorHover:h,closeIconColorPressed:g,closeColorHover:_,closeColorPressed:v,closeBorderRadius:y,closeIconSize:b,closeSize:x,boxShadow:S,colorPopover:C,colorEmbedded:w,colorEmbeddedModal:T,colorEmbeddedPopover:E,[s(`padding`,e)]:D,[s(`fontSize`,e)]:O,[s(`titleFontSize`,e)]:A},common:{cubicBezierEaseInOut:j}}=c.value,{top:M,left:N,bottom:P}=k(D);return{"--n-bezier":j,"--n-border-radius":d,"--n-color":t,"--n-color-modal":n,"--n-color-popover":C,"--n-color-embedded":w,"--n-color-embedded-modal":T,"--n-color-embedded-popover":E,"--n-color-target":r,"--n-text-color":i,"--n-line-height":p,"--n-action-color":u,"--n-title-text-color":a,"--n-title-font-weight":o,"--n-close-icon-color":m,"--n-close-icon-color-hover":h,"--n-close-icon-color-pressed":g,"--n-close-color-hover":_,"--n-close-color-pressed":v,"--n-border-color":l,"--n-box-shadow":S,"--n-padding-top":M,"--n-padding-bottom":P,"--n-padding-left":N,"--n-font-size":O,"--n-title-font-size":A,"--n-close-size":x,"--n-close-icon-size":b,"--n-close-border-radius":y}}),h=n?a(`card`,p(()=>f.value[0]),m,e):void 0;return{rtlEnabled:l,mergedClsPrefix:r,mergedTheme:c,handleCloseClick:t,cssVars:n?void 0:m,themeClass:h?.themeClass,onRender:h?.onRender}},render(){let{segmented:e,bordered:t,hoverable:n,mergedClsPrefix:r,rtlEnabled:i,onRender:a,embedded:s,tag:c,$slots:l}=this;return a?.(),C(c,{class:[`${r}-card`,this.themeClass,s&&`${r}-card--embedded`,{[`${r}-card--rtl`]:i,[`${r}-card--content-scrollable`]:this.contentScrollable,[`${r}-card--content${typeof e!=`boolean`&&e.content===`soft`?`-soft`:``}-segmented`]:e===!0||e!==!1&&e.content,[`${r}-card--footer${typeof e!=`boolean`&&e.footer===`soft`?`-soft`:``}-segmented`]:e===!0||e!==!1&&e.footer,[`${r}-card--action-segmented`]:e===!0||e!==!1&&e.action,[`${r}-card--bordered`]:t,[`${r}-card--hoverable`]:n}],style:this.cssVars,role:this.role},f(l.cover,e=>{let t=this.cover?o([this.cover()]):e;return t&&C(`div`,{class:`${r}-card-cover`,role:`none`},t)}),f(l.header,e=>{let{title:t}=this,n=t?o(typeof t==`function`?[t()]:[t]):e;return n||this.closable?C(`div`,{class:[`${r}-card-header`,this.headerClass],style:this.headerStyle,role:`heading`},C(`div`,{class:`${r}-card-header__main`,role:`heading`},n),f(l[`header-extra`],e=>{let t=this.headerExtra?o([this.headerExtra()]):e;return t&&C(`div`,{class:[`${r}-card-header__extra`,this.headerExtraClass],style:this.headerExtraStyle},t)}),this.closable&&C(A,{clsPrefix:r,class:`${r}-card-header__close`,onClick:this.handleCloseClick,focusable:this.closeFocusable,absolute:!0})):null}),f(l.default,e=>{let{content:t}=this,n=t?o(typeof t==`function`?[t()]:[t]):e;return n?this.contentScrollable?C(K,{class:`${r}-card__content-scrollbar`,contentClass:[`${r}-card-content`,this.contentClass],contentStyle:this.contentStyle},n):C(`div`,{class:[`${r}-card-content`,this.contentClass],style:this.contentStyle,role:`none`},n):null}),f(l.footer,e=>{let t=this.footer?o([this.footer()]):e;return t&&C(`div`,{class:[`${r}-card__footer`,this.footerClass],style:this.footerStyle,role:`none`},t)}),f(l.action,e=>{let t=this.action?o([this.action()]):e;return t&&C(`div`,{class:`${r}-card__action`,role:`none`},t)}))}});export{J as a,ce as c,W as d,ie as f,P as g,V as h,Z as i,oe as l,H as m,de as n,q as o,ne as p,X as r,K as s,fe as t,G as u};