import{Ct as e,Et as t,Fn as n,Ft as r,Pn as i,o as a,pn as o,rn as s,s as c,tn as l,wt as u,zn as d}from"./light-C4GSTmSC.js";function f(){let e=n(!1);return o(()=>{e.value=!0}),i(e)}var p=l({name:`BaseIconSwitchTransition`,setup(e,{slots:t}){let n=f();return()=>s(r,{name:`icon-switch-transition`,appear:n.value},t)}}),{cubicBezierEaseInOut:m}=c;function h({originalTransform:t=``,left:n=0,top:r=0,transition:i=`all .3s ${m} !important`}={}){return[e(`&.icon-switch-transition-enter-from, &.icon-switch-transition-leave-to`,{transform:`${t} scale(0.75)`,left:n,top:r,opacity:0}),e(`&.icon-switch-transition-enter-to, &.icon-switch-transition-leave-from`,{transform:`scale(1) ${t}`,left:n,top:r,opacity:1}),e(`&.icon-switch-transition-enter-active, &.icon-switch-transition-leave-active`,{transformOrigin:`center`,position:`absolute`,left:n,top:r,transition:i})]}var g=e([e(`@keyframes rotator`,`
 0% {
 -webkit-transform: rotate(0deg);
 transform: rotate(0deg);
 }
 100% {
 -webkit-transform: rotate(360deg);
 transform: rotate(360deg);
 }`),u(`base-loading`,`
 position: relative;
 line-height: 0;
 width: 1em;
 height: 1em;
 `,[t(`transition-wrapper`,`
 position: absolute;
 width: 100%;
 height: 100%;
 `,[h()]),t(`placeholder`,`
 position: absolute;
 left: 50%;
 top: 50%;
 transform: translateX(-50%) translateY(-50%);
 `,[h({left:`50%`,top:`50%`,originalTransform:`translateX(-50%) translateY(-50%)`})]),t(`container`,`
 animation: rotator 3s linear infinite both;
 `,[t(`icon`,`
 height: 1em;
 width: 1em;
 `)])])]),_=`1.6s`,v={strokeWidth:{type:Number,default:28},stroke:{type:String,default:void 0},scale:{type:Number,default:1},radius:{type:Number,default:100}},y=l({name:`BaseLoading`,props:Object.assign({clsPrefix:{type:String,required:!0},show:{type:Boolean,default:!0}},v),setup(e){a(`-base-loading`,g,d(e,`clsPrefix`))},render(){let{clsPrefix:e,radius:t,strokeWidth:n,stroke:r,scale:i}=this,a=t/i;return s(`div`,{class:`${e}-base-loading`,role:`img`,"aria-label":`loading`},s(p,null,{default:()=>this.show?s(`div`,{key:`icon`,class:`${e}-base-loading__transition-wrapper`},s(`div`,{class:`${e}-base-loading__container`},s(`svg`,{class:`${e}-base-loading__icon`,viewBox:`0 0 ${2*a} ${2*a}`,xmlns:`http://www.w3.org/2000/svg`,style:{color:r}},s(`g`,null,s(`animateTransform`,{attributeName:`transform`,type:`rotate`,values:`0 ${a} ${a};270 ${a} ${a}`,begin:`0s`,dur:_,fill:`freeze`,repeatCount:`indefinite`}),s(`circle`,{class:`${e}-base-loading__icon`,fill:`none`,stroke:`currentColor`,"stroke-width":n,"stroke-linecap":`round`,cx:a,cy:a,r:t-n/2,"stroke-dasharray":5.67*t,"stroke-dashoffset":18.48*t},s(`animateTransform`,{attributeName:`transform`,type:`rotate`,values:`0 ${a} ${a};135 ${a} ${a};450 ${a} ${a}`,begin:`0s`,dur:_,fill:`freeze`,repeatCount:`indefinite`}),s(`animate`,{attributeName:`stroke-dashoffset`,values:`${5.67*t};${1.42*t};${5.67*t}`,begin:`0s`,dur:_,fill:`freeze`,repeatCount:`indefinite`})))))):s(`div`,{key:`placeholder`,class:`${e}-base-loading__placeholder`},this.$slots)}))}});export{f as a,p as i,v as n,h as r,y as t};