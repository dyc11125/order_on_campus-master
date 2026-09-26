import{Et as e,Fn as t,It as n,Ot as r,Pn as i,Tt as a,o,pn as s,rn as c,s as l,tn as u,zn as d}from"./light-Qd9omagz.js";function f(){let e=t(!1);return s(()=>{e.value=!0}),i(e)}var p=u({name:`BaseIconSwitchTransition`,setup(e,{slots:t}){let r=f();return()=>c(n,{name:`icon-switch-transition`,appear:r.value},t)}}),{cubicBezierEaseInOut:m}=l;function h({originalTransform:e=``,left:t=0,top:n=0,transition:r=`all .3s ${m} !important`}={}){return[a(`&.icon-switch-transition-enter-from, &.icon-switch-transition-leave-to`,{transform:`${e} scale(0.75)`,left:t,top:n,opacity:0}),a(`&.icon-switch-transition-enter-to, &.icon-switch-transition-leave-from`,{transform:`scale(1) ${e}`,left:t,top:n,opacity:1}),a(`&.icon-switch-transition-enter-active, &.icon-switch-transition-leave-active`,{transformOrigin:`center`,position:`absolute`,left:t,top:n,transition:r})]}var g=a([a(`@keyframes rotator`,`
 0% {
 -webkit-transform: rotate(0deg);
 transform: rotate(0deg);
 }
 100% {
 -webkit-transform: rotate(360deg);
 transform: rotate(360deg);
 }`),e(`base-loading`,`
 position: relative;
 line-height: 0;
 width: 1em;
 height: 1em;
 `,[r(`transition-wrapper`,`
 position: absolute;
 width: 100%;
 height: 100%;
 `,[h()]),r(`placeholder`,`
 position: absolute;
 left: 50%;
 top: 50%;
 transform: translateX(-50%) translateY(-50%);
 `,[h({left:`50%`,top:`50%`,originalTransform:`translateX(-50%) translateY(-50%)`})]),r(`container`,`
 animation: rotator 3s linear infinite both;
 `,[r(`icon`,`
 height: 1em;
 width: 1em;
 `)])])]),_=`1.6s`,v={strokeWidth:{type:Number,default:28},stroke:{type:String,default:void 0},scale:{type:Number,default:1},radius:{type:Number,default:100}},y=u({name:`BaseLoading`,props:Object.assign({clsPrefix:{type:String,required:!0},show:{type:Boolean,default:!0}},v),setup(e){o(`-base-loading`,g,d(e,`clsPrefix`))},render(){let{clsPrefix:e,radius:t,strokeWidth:n,stroke:r,scale:i}=this,a=t/i;return c(`div`,{class:`${e}-base-loading`,role:`img`,"aria-label":`loading`},c(p,null,{default:()=>this.show?c(`div`,{key:`icon`,class:`${e}-base-loading__transition-wrapper`},c(`div`,{class:`${e}-base-loading__container`},c(`svg`,{class:`${e}-base-loading__icon`,viewBox:`0 0 ${2*a} ${2*a}`,xmlns:`http://www.w3.org/2000/svg`,style:{color:r}},c(`g`,null,c(`animateTransform`,{attributeName:`transform`,type:`rotate`,values:`0 ${a} ${a};270 ${a} ${a}`,begin:`0s`,dur:_,fill:`freeze`,repeatCount:`indefinite`}),c(`circle`,{class:`${e}-base-loading__icon`,fill:`none`,stroke:`currentColor`,"stroke-width":n,"stroke-linecap":`round`,cx:a,cy:a,r:t-n/2,"stroke-dasharray":5.67*t,"stroke-dashoffset":18.48*t},c(`animateTransform`,{attributeName:`transform`,type:`rotate`,values:`0 ${a} ${a};135 ${a} ${a};450 ${a} ${a}`,begin:`0s`,dur:_,fill:`freeze`,repeatCount:`indefinite`}),c(`animate`,{attributeName:`stroke-dashoffset`,values:`${5.67*t};${1.42*t};${5.67*t}`,begin:`0s`,dur:_,fill:`freeze`,repeatCount:`indefinite`})))))):c(`div`,{key:`placeholder`,class:`${e}-base-loading__placeholder`},this.$slots)}))}});export{f as a,p as i,v as n,h as r,y as t};