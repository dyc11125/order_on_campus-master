import{$ as e,At as t,Bt as n,Ft as r,J as i,Mt as a,Nt as o,Pt as s,Rn as c,U as l,Un as u,Vt as d,W as f,Z as p,Zt as m,_n as h,an as g,c as _,ct as v,d as y,dn as b,i as x,kt as S,l as C,ln as w,lt as T,mn as E,ot as D,sn as O,st as k,u as A,xn as j,zn as M}from"./Icon-HQkdrn-v.js";import{n as N,t as P}from"./color-to-class-Czn6_Nge.js";function F(){let e=M(!1);return h(()=>{e.value=!0}),c(e)}var I=k(`n-form-item`);function L(e,{defaultSize:t=`medium`,mergedSize:n,mergedDisabled:r}={}){let i=w(I,null);j(I,null);let a=m(n?()=>n(i):()=>{let{size:n}=e;if(n)return n;if(i){let{mergedSize:e}=i;if(e.value!==void 0)return e.value}return t}),o=m(r?()=>r(i):()=>{let{disabled:t}=e;return t===void 0?i?i.disabled.value:!1:t}),s=m(()=>{let{status:t}=e;return t||i?.mergedValidationStatus.value});return E(()=>{i&&i.restoreValidation()}),{mergedSizeRef:a,mergedDisabledRef:o,mergedStatusRef:s,nTriggerFormBlur(){i&&i.handleContentBlur()},nTriggerFormChange(){i&&i.handleContentChange()},nTriggerFormFocus(){i&&i.handleContentFocus()},nTriggerFormInput(){i&&i.handleContentInput()}}}var R=g({name:`BaseIconSwitchTransition`,setup(e,{slots:t}){let r=F();return()=>O(n,{name:`icon-switch-transition`,appear:r.value},t)}}),{cubicBezierEaseInOut:z}=A;function B({originalTransform:e=``,left:t=0,top:n=0,transition:r=`all .3s ${z} !important`}={}){return[S(`&.icon-switch-transition-enter-from, &.icon-switch-transition-leave-to`,{transform:`${e} scale(0.75)`,left:t,top:n,opacity:0}),S(`&.icon-switch-transition-enter-to, &.icon-switch-transition-leave-from`,{transform:`scale(1) ${e}`,left:t,top:n,opacity:1}),S(`&.icon-switch-transition-enter-active, &.icon-switch-transition-leave-active`,{transformOrigin:`center`,position:`absolute`,left:t,top:n,transition:r})]}var V=g({name:`FadeInExpandTransition`,props:{appear:Boolean,group:Boolean,mode:String,onLeave:Function,onAfterLeave:Function,onAfterEnter:Function,width:Boolean,reverse:Boolean},setup(e,{slots:t}){function r(t){e.width?t.style.maxWidth=`${t.offsetWidth}px`:t.style.maxHeight=`${t.offsetHeight}px`,t.offsetWidth}function i(t){e.width?t.style.maxWidth=`0`:t.style.maxHeight=`0`,t.offsetWidth;let{onLeave:n}=e;n&&n()}function a(t){e.width?t.style.maxWidth=``:t.style.maxHeight=``;let{onAfterLeave:n}=e;n&&n()}function o(t){if(t.style.transition=`none`,e.width){let e=t.offsetWidth;t.style.maxWidth=`0`,t.offsetWidth,t.style.transition=``,t.style.maxWidth=`${e}px`}else if(e.reverse)t.style.maxHeight=`${t.offsetHeight}px`,t.offsetHeight,t.style.transition=``,t.style.maxHeight=`0`;else{let e=t.offsetHeight;t.style.maxHeight=`0`,t.offsetWidth,t.style.transition=``,t.style.maxHeight=`${e}px`}t.offsetWidth}function s(t){var n;e.width?t.style.maxWidth=``:e.reverse||(t.style.maxHeight=``),(n=e.onAfterEnter)==null||n.call(e)}return()=>{let{group:c,width:l,appear:u,mode:f}=e,p=c?d:n,m={name:l?`fade-in-width-expand-transition`:`fade-in-height-expand-transition`,appear:u,onEnter:o,onAfterEnter:s,onBeforeLeave:r,onLeave:i,onAfterLeave:a};return c||(m.mode=f),O(p,m,t)}}}),ee=S([S(`@keyframes rotator`,`
 0% {
 -webkit-transform: rotate(0deg);
 transform: rotate(0deg);
 }
 100% {
 -webkit-transform: rotate(360deg);
 transform: rotate(360deg);
 }`),t(`base-loading`,`
 position: relative;
 line-height: 0;
 width: 1em;
 height: 1em;
 `,[a(`transition-wrapper`,`
 position: absolute;
 width: 100%;
 height: 100%;
 `,[B()]),a(`placeholder`,`
 position: absolute;
 left: 50%;
 top: 50%;
 transform: translateX(-50%) translateY(-50%);
 `,[B({left:`50%`,top:`50%`,originalTransform:`translateX(-50%) translateY(-50%)`})]),a(`container`,`
 animation: rotator 3s linear infinite both;
 `,[a(`icon`,`
 height: 1em;
 width: 1em;
 `)])])]),H=`1.6s`,U={strokeWidth:{type:Number,default:28},stroke:{type:String,default:void 0},scale:{type:Number,default:1},radius:{type:Number,default:100}},W=g({name:`BaseLoading`,props:Object.assign({clsPrefix:{type:String,required:!0},show:{type:Boolean,default:!0}},U),setup(e){C(`-base-loading`,ee,u(e,`clsPrefix`))},render(){let{clsPrefix:e,radius:t,strokeWidth:n,stroke:r,scale:i}=this,a=t/i;return O(`div`,{class:`${e}-base-loading`,role:`img`,"aria-label":`loading`},O(R,null,{default:()=>this.show?O(`div`,{key:`icon`,class:`${e}-base-loading__transition-wrapper`},O(`div`,{class:`${e}-base-loading__container`},O(`svg`,{class:`${e}-base-loading__icon`,viewBox:`0 0 ${2*a} ${2*a}`,xmlns:`http://www.w3.org/2000/svg`,style:{color:r}},O(`g`,null,O(`animateTransform`,{attributeName:`transform`,type:`rotate`,values:`0 ${a} ${a};270 ${a} ${a}`,begin:`0s`,dur:H,fill:`freeze`,repeatCount:`indefinite`}),O(`circle`,{class:`${e}-base-loading__icon`,fill:`none`,stroke:`currentColor`,"stroke-width":n,"stroke-linecap":`round`,cx:a,cy:a,r:t-n/2,"stroke-dasharray":5.67*t,"stroke-dashoffset":18.48*t},O(`animateTransform`,{attributeName:`transform`,type:`rotate`,values:`0 ${a} ${a};135 ${a} ${a};450 ${a} ${a}`,begin:`0s`,dur:H,fill:`freeze`,repeatCount:`indefinite`}),O(`animate`,{attributeName:`stroke-dashoffset`,values:`${5.67*t};${1.42*t};${5.67*t}`,begin:`0s`,dur:H,fill:`freeze`,repeatCount:`indefinite`})))))):O(`div`,{key:`placeholder`,class:`${e}-base-loading__placeholder`},this.$slots)}))}}),{cubicBezierEaseInOut:G}=A;function K({duration:e=`.2s`,delay:t=`.1s`}={}){return[S(`&.fade-in-width-expand-transition-leave-from, &.fade-in-width-expand-transition-enter-to`,{opacity:1}),S(`&.fade-in-width-expand-transition-leave-to, &.fade-in-width-expand-transition-enter-from`,`
 opacity: 0!important;
 margin-left: 0!important;
 margin-right: 0!important;
 `),S(`&.fade-in-width-expand-transition-leave-active`,`
 overflow: hidden;
 transition:
 opacity ${e} ${G},
 max-width ${e} ${G} ${t},
 margin-left ${e} ${G} ${t},
 margin-right ${e} ${G} ${t};
 `),S(`&.fade-in-width-expand-transition-enter-active`,`
 overflow: hidden;
 transition:
 opacity ${e} ${G} ${t},
 max-width ${e} ${G},
 margin-left ${e} ${G},
 margin-right ${e} ${G};
 `)]}var te=t(`base-wave`,`
 position: absolute;
 left: 0;
 right: 0;
 top: 0;
 bottom: 0;
 border-radius: inherit;
`),q=g({name:`BaseWave`,props:{clsPrefix:{type:String,required:!0}},setup(e){C(`-base-wave`,te,u(e,`clsPrefix`));let t=M(null),n=M(!1),r=null;return E(()=>{r!==null&&window.clearTimeout(r)}),{active:n,selfRef:t,play(){r!==null&&(window.clearTimeout(r),n.value=!1,r=null),b(()=>{var e;(e=t.value)==null||e.offsetHeight,n.value=!0,r=window.setTimeout(()=>{n.value=!1,r=null},1e3)})}}},render(){let{clsPrefix:e}=this;return O(`div`,{ref:`selfRef`,"aria-hidden":!0,class:[`${e}-base-wave`,this.active&&`${e}-base-wave--active`]})}}),ne=D&&`chrome`in window;D&&navigator.userAgent.includes(`Firefox`);var J=D&&navigator.userAgent.includes(`Safari`)&&!ne;function Y(e){return T(e,[255,255,255,.16])}function X(e){return T(e,[0,0,0,.12])}var Z=k(`n-button-group`),re={paddingTiny:`0 6px`,paddingSmall:`0 10px`,paddingMedium:`0 14px`,paddingLarge:`0 18px`,paddingRoundTiny:`0 10px`,paddingRoundSmall:`0 14px`,paddingRoundMedium:`0 18px`,paddingRoundLarge:`0 22px`,iconMarginTiny:`6px`,iconMarginSmall:`6px`,iconMarginMedium:`6px`,iconMarginLarge:`6px`,iconSizeTiny:`14px`,iconSizeSmall:`18px`,iconSizeMedium:`18px`,iconSizeLarge:`20px`,rippleDuration:`.6s`};function Q(e){let{heightTiny:t,heightSmall:n,heightMedium:r,heightLarge:i,borderRadius:a,fontSizeTiny:o,fontSizeSmall:s,fontSizeMedium:c,fontSizeLarge:l,opacityDisabled:u,textColor2:d,textColor3:f,primaryColorHover:p,primaryColorPressed:m,borderColor:h,primaryColor:g,baseColor:_,infoColor:v,infoColorHover:y,infoColorPressed:b,successColor:x,successColorHover:S,successColorPressed:C,warningColor:w,warningColorHover:T,warningColorPressed:E,errorColor:D,errorColorHover:O,errorColorPressed:k,fontWeight:A,buttonColor2:j,buttonColor2Hover:M,buttonColor2Pressed:N,fontWeightStrong:P}=e;return Object.assign(Object.assign({},re),{heightTiny:t,heightSmall:n,heightMedium:r,heightLarge:i,borderRadiusTiny:a,borderRadiusSmall:a,borderRadiusMedium:a,borderRadiusLarge:a,fontSizeTiny:o,fontSizeSmall:s,fontSizeMedium:c,fontSizeLarge:l,opacityDisabled:u,colorOpacitySecondary:`0.16`,colorOpacitySecondaryHover:`0.22`,colorOpacitySecondaryPressed:`0.28`,colorSecondary:j,colorSecondaryHover:M,colorSecondaryPressed:N,colorTertiary:j,colorTertiaryHover:M,colorTertiaryPressed:N,colorQuaternary:`#0000`,colorQuaternaryHover:M,colorQuaternaryPressed:N,color:`#0000`,colorHover:`#0000`,colorPressed:`#0000`,colorFocus:`#0000`,colorDisabled:`#0000`,textColor:d,textColorTertiary:f,textColorHover:p,textColorPressed:m,textColorFocus:p,textColorDisabled:d,textColorText:d,textColorTextHover:p,textColorTextPressed:m,textColorTextFocus:p,textColorTextDisabled:d,textColorGhost:d,textColorGhostHover:p,textColorGhostPressed:m,textColorGhostFocus:p,textColorGhostDisabled:d,border:`1px solid ${h}`,borderHover:`1px solid ${p}`,borderPressed:`1px solid ${m}`,borderFocus:`1px solid ${p}`,borderDisabled:`1px solid ${h}`,rippleColor:g,colorPrimary:g,colorHoverPrimary:p,colorPressedPrimary:m,colorFocusPrimary:p,colorDisabledPrimary:g,textColorPrimary:_,textColorHoverPrimary:_,textColorPressedPrimary:_,textColorFocusPrimary:_,textColorDisabledPrimary:_,textColorTextPrimary:g,textColorTextHoverPrimary:p,textColorTextPressedPrimary:m,textColorTextFocusPrimary:p,textColorTextDisabledPrimary:d,textColorGhostPrimary:g,textColorGhostHoverPrimary:p,textColorGhostPressedPrimary:m,textColorGhostFocusPrimary:p,textColorGhostDisabledPrimary:g,borderPrimary:`1px solid ${g}`,borderHoverPrimary:`1px solid ${p}`,borderPressedPrimary:`1px solid ${m}`,borderFocusPrimary:`1px solid ${p}`,borderDisabledPrimary:`1px solid ${g}`,rippleColorPrimary:g,colorInfo:v,colorHoverInfo:y,colorPressedInfo:b,colorFocusInfo:y,colorDisabledInfo:v,textColorInfo:_,textColorHoverInfo:_,textColorPressedInfo:_,textColorFocusInfo:_,textColorDisabledInfo:_,textColorTextInfo:v,textColorTextHoverInfo:y,textColorTextPressedInfo:b,textColorTextFocusInfo:y,textColorTextDisabledInfo:d,textColorGhostInfo:v,textColorGhostHoverInfo:y,textColorGhostPressedInfo:b,textColorGhostFocusInfo:y,textColorGhostDisabledInfo:v,borderInfo:`1px solid ${v}`,borderHoverInfo:`1px solid ${y}`,borderPressedInfo:`1px solid ${b}`,borderFocusInfo:`1px solid ${y}`,borderDisabledInfo:`1px solid ${v}`,rippleColorInfo:v,colorSuccess:x,colorHoverSuccess:S,colorPressedSuccess:C,colorFocusSuccess:S,colorDisabledSuccess:x,textColorSuccess:_,textColorHoverSuccess:_,textColorPressedSuccess:_,textColorFocusSuccess:_,textColorDisabledSuccess:_,textColorTextSuccess:x,textColorTextHoverSuccess:S,textColorTextPressedSuccess:C,textColorTextFocusSuccess:S,textColorTextDisabledSuccess:d,textColorGhostSuccess:x,textColorGhostHoverSuccess:S,textColorGhostPressedSuccess:C,textColorGhostFocusSuccess:S,textColorGhostDisabledSuccess:x,borderSuccess:`1px solid ${x}`,borderHoverSuccess:`1px solid ${S}`,borderPressedSuccess:`1px solid ${C}`,borderFocusSuccess:`1px solid ${S}`,borderDisabledSuccess:`1px solid ${x}`,rippleColorSuccess:x,colorWarning:w,colorHoverWarning:T,colorPressedWarning:E,colorFocusWarning:T,colorDisabledWarning:w,textColorWarning:_,textColorHoverWarning:_,textColorPressedWarning:_,textColorFocusWarning:_,textColorDisabledWarning:_,textColorTextWarning:w,textColorTextHoverWarning:T,textColorTextPressedWarning:E,textColorTextFocusWarning:T,textColorTextDisabledWarning:d,textColorGhostWarning:w,textColorGhostHoverWarning:T,textColorGhostPressedWarning:E,textColorGhostFocusWarning:T,textColorGhostDisabledWarning:w,borderWarning:`1px solid ${w}`,borderHoverWarning:`1px solid ${T}`,borderPressedWarning:`1px solid ${E}`,borderFocusWarning:`1px solid ${T}`,borderDisabledWarning:`1px solid ${w}`,rippleColorWarning:w,colorError:D,colorHoverError:O,colorPressedError:k,colorFocusError:O,colorDisabledError:D,textColorError:_,textColorHoverError:_,textColorPressedError:_,textColorFocusError:_,textColorDisabledError:_,textColorTextError:D,textColorTextHoverError:O,textColorTextPressedError:k,textColorTextFocusError:O,textColorTextDisabledError:d,textColorGhostError:D,textColorGhostHoverError:O,textColorGhostPressedError:k,textColorGhostFocusError:O,textColorGhostDisabledError:D,borderError:`1px solid ${D}`,borderHoverError:`1px solid ${O}`,borderPressedError:`1px solid ${k}`,borderFocusError:`1px solid ${O}`,borderDisabledError:`1px solid ${D}`,rippleColorError:D,waveOpacity:`0.6`,fontWeight:A,fontWeightStrong:P})}var $={name:`Button`,common:x,self:Q},ie=S([t(`button`,`
 margin: 0;
 font-weight: var(--n-font-weight);
 line-height: 1;
 font-family: inherit;
 padding: var(--n-padding);
 height: var(--n-height);
 font-size: var(--n-font-size);
 border-radius: var(--n-border-radius);
 color: var(--n-text-color);
 background-color: var(--n-color);
 width: var(--n-width);
 white-space: nowrap;
 outline: none;
 position: relative;
 z-index: auto;
 border: none;
 display: inline-flex;
 flex-wrap: nowrap;
 flex-shrink: 0;
 align-items: center;
 justify-content: center;
 user-select: none;
 -webkit-user-select: none;
 text-align: center;
 cursor: pointer;
 text-decoration: none;
 transition:
 color .3s var(--n-bezier),
 background-color .3s var(--n-bezier),
 opacity .3s var(--n-bezier),
 border-color .3s var(--n-bezier);
 `,[o(`color`,[a(`border`,{borderColor:`var(--n-border-color)`}),o(`disabled`,[a(`border`,{borderColor:`var(--n-border-color-disabled)`})]),s(`disabled`,[S(`&:focus`,[a(`state-border`,{borderColor:`var(--n-border-color-focus)`})]),S(`&:hover`,[a(`state-border`,{borderColor:`var(--n-border-color-hover)`})]),S(`&:active`,[a(`state-border`,{borderColor:`var(--n-border-color-pressed)`})]),o(`pressed`,[a(`state-border`,{borderColor:`var(--n-border-color-pressed)`})])])]),o(`disabled`,{backgroundColor:`var(--n-color-disabled)`,color:`var(--n-text-color-disabled)`},[a(`border`,{border:`var(--n-border-disabled)`})]),s(`disabled`,[S(`&:focus`,{backgroundColor:`var(--n-color-focus)`,color:`var(--n-text-color-focus)`},[a(`state-border`,{border:`var(--n-border-focus)`})]),S(`&:hover`,{backgroundColor:`var(--n-color-hover)`,color:`var(--n-text-color-hover)`},[a(`state-border`,{border:`var(--n-border-hover)`})]),S(`&:active`,{backgroundColor:`var(--n-color-pressed)`,color:`var(--n-text-color-pressed)`},[a(`state-border`,{border:`var(--n-border-pressed)`})]),o(`pressed`,{backgroundColor:`var(--n-color-pressed)`,color:`var(--n-text-color-pressed)`},[a(`state-border`,{border:`var(--n-border-pressed)`})])]),o(`loading`,`cursor: wait;`),t(`base-wave`,`
 pointer-events: none;
 top: 0;
 right: 0;
 bottom: 0;
 left: 0;
 animation-iteration-count: 1;
 animation-duration: var(--n-ripple-duration);
 animation-timing-function: var(--n-bezier-ease-out), var(--n-bezier-ease-out);
 `,[o(`active`,{zIndex:1,animationName:`button-wave-spread, button-wave-opacity`})]),D&&`MozBoxSizing`in document.createElement(`div`).style?S(`&::moz-focus-inner`,{border:0}):null,a(`border, state-border`,`
 position: absolute;
 left: 0;
 top: 0;
 right: 0;
 bottom: 0;
 border-radius: inherit;
 transition: border-color .3s var(--n-bezier);
 pointer-events: none;
 `),a(`border`,`
 border: var(--n-border);
 `),a(`state-border`,`
 border: var(--n-border);
 border-color: #0000;
 z-index: 1;
 `),a(`icon`,`
 margin: var(--n-icon-margin);
 margin-left: 0;
 height: var(--n-icon-size);
 width: var(--n-icon-size);
 max-width: var(--n-icon-size);
 font-size: var(--n-icon-size);
 position: relative;
 flex-shrink: 0;
 `,[t(`icon-slot`,`
 height: var(--n-icon-size);
 width: var(--n-icon-size);
 position: absolute;
 left: 0;
 top: 50%;
 transform: translateY(-50%);
 display: flex;
 align-items: center;
 justify-content: center;
 `,[B({top:`50%`,originalTransform:`translateY(-50%)`})]),K()]),a(`content`,`
 display: flex;
 align-items: center;
 flex-wrap: nowrap;
 min-width: 0;
 `,[S(`~`,[a(`icon`,{margin:`var(--n-icon-margin)`,marginRight:0})])]),o(`block`,`
 display: flex;
 width: 100%;
 `),o(`dashed`,[a(`border, state-border`,{borderStyle:`dashed !important`})]),o(`disabled`,{cursor:`not-allowed`,opacity:`var(--n-opacity-disabled)`})]),S(`@keyframes button-wave-spread`,{from:{boxShadow:`0 0 0.5px 0 var(--n-ripple-color)`},to:{boxShadow:`0 0 0.5px 4.5px var(--n-ripple-color)`}}),S(`@keyframes button-wave-opacity`,{from:{opacity:`var(--n-wave-opacity)`},to:{opacity:0}})]),ae=Object.assign(Object.assign({},_.props),{color:String,textColor:String,text:Boolean,block:Boolean,loading:Boolean,disabled:Boolean,circle:Boolean,size:String,ghost:Boolean,round:Boolean,secondary:Boolean,tertiary:Boolean,quaternary:Boolean,strong:Boolean,focusable:{type:Boolean,default:!0},keyboard:{type:Boolean,default:!0},tag:{type:String,default:`button`},type:{type:String,default:`default`},dashed:Boolean,renderIcon:Function,iconPlacement:{type:String,default:`left`},attrType:{type:String,default:`button`},bordered:{type:Boolean,default:!0},onClick:[Function,Array],nativeFocusBehavior:{type:Boolean,default:!J},spinProps:Object}),oe=g({name:`Button`,props:ae,slots:Object,setup(t){let n=M(null),i=M(null),a=M(!1),o=N(()=>!t.quaternary&&!t.tertiary&&!t.secondary&&!t.text&&(!t.color||t.ghost||t.dashed)&&t.bordered),s=w(Z,{}),{inlineThemeDisabled:c,mergedClsPrefixRef:u,mergedRtlRef:d,mergedComponentPropsRef:p}=f(t),{mergedSizeRef:h}=L({},{defaultSize:`medium`,mergedSize:e=>{let{size:n}=t;if(n)return n;let{size:r}=s;if(r)return r;let{mergedSize:i}=e||{};return i?i.value:p?.value?.Button?.size||`medium`}}),g=m(()=>t.focusable&&!t.disabled),b=e=>{var r;g.value||e.preventDefault(),!t.nativeFocusBehavior&&(e.preventDefault(),!t.disabled&&g.value&&((r=n.value)==null||r.focus({preventScroll:!0})))},x=n=>{var r;if(!t.disabled&&!t.loading){let{onClick:a}=t;a&&e(a,n),t.text||(r=i.value)==null||r.play()}},S=e=>{switch(e.key){case`Enter`:if(!t.keyboard)return;a.value=!1}},C=e=>{switch(e.key){case`Enter`:if(!t.keyboard||t.loading){e.preventDefault();return}a.value=!0}},T=()=>{a.value=!1},E=_(`Button`,`-button`,ie,$,t,u),D=y(`Button`,d,u),O=m(()=>{let{common:{cubicBezierEaseInOut:e,cubicBezierEaseOut:n},self:i}=E.value,{rippleDuration:a,opacityDisabled:o,fontWeight:s,fontWeightStrong:c}=i,l=h.value,{dashed:u,type:d,ghost:f,text:p,color:m,round:g,circle:_,textColor:y,secondary:b,tertiary:x,quaternary:S,strong:C}=t,w={"--n-font-weight":C?c:s},T={"--n-color":`initial`,"--n-color-hover":`initial`,"--n-color-pressed":`initial`,"--n-color-focus":`initial`,"--n-color-disabled":`initial`,"--n-ripple-color":`initial`,"--n-text-color":`initial`,"--n-text-color-hover":`initial`,"--n-text-color-pressed":`initial`,"--n-text-color-focus":`initial`,"--n-text-color-disabled":`initial`},D=d===`tertiary`,O=d==="default",k=D?`default`:d;if(p){let e=y||m;T={"--n-color":`#0000`,"--n-color-hover":`#0000`,"--n-color-pressed":`#0000`,"--n-color-focus":`#0000`,"--n-color-disabled":`#0000`,"--n-ripple-color":`#0000`,"--n-text-color":e||i[r(`textColorText`,k)],"--n-text-color-hover":e?Y(e):i[r(`textColorTextHover`,k)],"--n-text-color-pressed":e?X(e):i[r(`textColorTextPressed`,k)],"--n-text-color-focus":e?Y(e):i[r(`textColorTextHover`,k)],"--n-text-color-disabled":e||i[r(`textColorTextDisabled`,k)]}}else if(f||u){let e=y||m;T={"--n-color":`#0000`,"--n-color-hover":`#0000`,"--n-color-pressed":`#0000`,"--n-color-focus":`#0000`,"--n-color-disabled":`#0000`,"--n-ripple-color":m||i[r(`rippleColor`,k)],"--n-text-color":e||i[r(`textColorGhost`,k)],"--n-text-color-hover":e?Y(e):i[r(`textColorGhostHover`,k)],"--n-text-color-pressed":e?X(e):i[r(`textColorGhostPressed`,k)],"--n-text-color-focus":e?Y(e):i[r(`textColorGhostHover`,k)],"--n-text-color-disabled":e||i[r(`textColorGhostDisabled`,k)]}}else if(b){let e=O?i.textColor:D?i.textColorTertiary:i[r(`color`,k)],t=m||e,n=d!=="default"&&d!==`tertiary`;T={"--n-color":n?v(t,{alpha:Number(i.colorOpacitySecondary)}):i.colorSecondary,"--n-color-hover":n?v(t,{alpha:Number(i.colorOpacitySecondaryHover)}):i.colorSecondaryHover,"--n-color-pressed":n?v(t,{alpha:Number(i.colorOpacitySecondaryPressed)}):i.colorSecondaryPressed,"--n-color-focus":n?v(t,{alpha:Number(i.colorOpacitySecondaryHover)}):i.colorSecondaryHover,"--n-color-disabled":i.colorSecondary,"--n-ripple-color":`#0000`,"--n-text-color":t,"--n-text-color-hover":t,"--n-text-color-pressed":t,"--n-text-color-focus":t,"--n-text-color-disabled":t}}else if(x||S){let e=O?i.textColor:D?i.textColorTertiary:i[r(`color`,k)],t=m||e;x?(T[`--n-color`]=i.colorTertiary,T[`--n-color-hover`]=i.colorTertiaryHover,T[`--n-color-pressed`]=i.colorTertiaryPressed,T[`--n-color-focus`]=i.colorSecondaryHover,T[`--n-color-disabled`]=i.colorTertiary):(T[`--n-color`]=i.colorQuaternary,T[`--n-color-hover`]=i.colorQuaternaryHover,T[`--n-color-pressed`]=i.colorQuaternaryPressed,T[`--n-color-focus`]=i.colorQuaternaryHover,T[`--n-color-disabled`]=i.colorQuaternary),T[`--n-ripple-color`]=`#0000`,T[`--n-text-color`]=t,T[`--n-text-color-hover`]=t,T[`--n-text-color-pressed`]=t,T[`--n-text-color-focus`]=t,T[`--n-text-color-disabled`]=t}else T={"--n-color":m||i[r(`color`,k)],"--n-color-hover":m?Y(m):i[r(`colorHover`,k)],"--n-color-pressed":m?X(m):i[r(`colorPressed`,k)],"--n-color-focus":m?Y(m):i[r(`colorFocus`,k)],"--n-color-disabled":m||i[r(`colorDisabled`,k)],"--n-ripple-color":m||i[r(`rippleColor`,k)],"--n-text-color":y||(m?i.textColorPrimary:D?i.textColorTertiary:i[r(`textColor`,k)]),"--n-text-color-hover":y||(m?i.textColorHoverPrimary:i[r(`textColorHover`,k)]),"--n-text-color-pressed":y||(m?i.textColorPressedPrimary:i[r(`textColorPressed`,k)]),"--n-text-color-focus":y||(m?i.textColorFocusPrimary:i[r(`textColorFocus`,k)]),"--n-text-color-disabled":y||(m?i.textColorDisabledPrimary:i[r(`textColorDisabled`,k)])};let A={"--n-border":`initial`,"--n-border-hover":`initial`,"--n-border-pressed":`initial`,"--n-border-focus":`initial`,"--n-border-disabled":`initial`};A=p?{"--n-border":`none`,"--n-border-hover":`none`,"--n-border-pressed":`none`,"--n-border-focus":`none`,"--n-border-disabled":`none`}:{"--n-border":i[r(`border`,k)],"--n-border-hover":i[r(`borderHover`,k)],"--n-border-pressed":i[r(`borderPressed`,k)],"--n-border-focus":i[r(`borderFocus`,k)],"--n-border-disabled":i[r(`borderDisabled`,k)]};let{[r(`height`,l)]:j,[r(`fontSize`,l)]:M,[r(`padding`,l)]:N,[r(`paddingRound`,l)]:P,[r(`iconSize`,l)]:F,[r(`borderRadius`,l)]:I,[r(`iconMargin`,l)]:L,waveOpacity:R}=i,z={"--n-width":_&&!p?j:`initial`,"--n-height":p?`initial`:j,"--n-font-size":M,"--n-padding":_||p?`initial`:g?P:N,"--n-icon-size":F,"--n-icon-margin":L,"--n-border-radius":p?`initial`:_||g?j:I};return Object.assign(Object.assign(Object.assign(Object.assign({"--n-bezier":e,"--n-bezier-ease-out":n,"--n-ripple-duration":a,"--n-opacity-disabled":o,"--n-wave-opacity":R},w),T),A),z)}),k=c?l(`button`,m(()=>{let e=``,{dashed:n,type:r,ghost:i,text:a,color:o,round:s,circle:c,textColor:l,secondary:u,tertiary:d,quaternary:f,strong:p}=t;n&&(e+=`a`),i&&(e+=`b`),a&&(e+=`c`),s&&(e+=`d`),c&&(e+=`e`),u&&(e+=`f`),d&&(e+=`g`),f&&(e+=`h`),p&&(e+=`i`),o&&(e+=`j${P(o)}`),l&&(e+=`k${P(l)}`);let{value:m}=h;return e+=`l${m[0]}`,e+=`m${r[0]}`,e}),O,t):void 0;return{selfElRef:n,waveElRef:i,mergedClsPrefix:u,mergedFocusable:g,mergedSize:h,showBorder:o,enterPressed:a,rtlEnabled:D,handleMousedown:b,handleKeydown:C,handleBlur:T,handleKeyup:S,handleClick:x,customColorCssVars:m(()=>{let{color:e}=t;if(!e)return null;let n=Y(e);return{"--n-border-color":e,"--n-border-color-hover":n,"--n-border-color-pressed":X(e),"--n-border-color-focus":n,"--n-border-color-disabled":e}}),cssVars:c?void 0:O,themeClass:k?.themeClass,onRender:k?.onRender}},render(){let{mergedClsPrefix:e,tag:t,onRender:n}=this;n?.();let r=p(this.$slots.default,t=>t&&O(`span`,{class:`${e}-button__content`},t));return O(t,{ref:`selfElRef`,class:[this.themeClass,`${e}-button`,`${e}-button--${this.type}-type`,`${e}-button--${this.mergedSize}-type`,this.rtlEnabled&&`${e}-button--rtl`,this.disabled&&`${e}-button--disabled`,this.block&&`${e}-button--block`,this.enterPressed&&`${e}-button--pressed`,!this.text&&this.dashed&&`${e}-button--dashed`,this.color&&`${e}-button--color`,this.secondary&&`${e}-button--secondary`,this.loading&&`${e}-button--loading`,this.ghost&&`${e}-button--ghost`],tabindex:this.mergedFocusable?0:-1,type:this.attrType,style:this.cssVars,disabled:this.disabled,onClick:this.handleClick,onBlur:this.handleBlur,onMousedown:this.handleMousedown,onKeyup:this.handleKeyup,onKeydown:this.handleKeydown},this.iconPlacement===`right`&&r,O(V,{width:!0},{default:()=>p(this.$slots.icon,t=>(this.loading||this.renderIcon||t)&&O(`span`,{class:`${e}-button__icon`,style:{margin:i(this.$slots.default)?`0`:``}},O(R,null,{default:()=>this.loading?O(W,Object.assign({clsPrefix:e,key:`loading`,class:`${e}-icon-slot`,strokeWidth:20},this.spinProps)):O(`div`,{key:`icon`,class:`${e}-icon-slot`,role:`none`},this.renderIcon?this.renderIcon():t)})))}),this.iconPlacement===`left`&&r,this.text?null:O(q,{ref:`waveElRef`,clsPrefix:e}),this.showBorder?O(`div`,{"aria-hidden":!0,class:`${e}-button__border`,style:this.customColorCssVars}):null,this.showBorder?O(`div`,{"aria-hidden":!0,class:`${e}-button__state-border`,style:this.customColorCssVars}):null)}}),se=oe;export{F as _,Q as a,q as c,U as d,V as f,L as g,I as h,$ as i,K as l,R as m,se as n,Z as o,B as p,ae as r,J as s,oe as t,W as u};