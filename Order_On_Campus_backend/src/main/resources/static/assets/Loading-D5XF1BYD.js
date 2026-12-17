import{At as e,Dt as t,Ot as n,Rn as r,Un as i,_n as a,an as o,l as s,sn as c,u as l,zn as u,zt as d}from"./Icon-BaOgADwG.js";function f(){let e=u(!1);return a(()=>{e.value=!0}),r(e)}var p=o({name:`BaseIconSwitchTransition`,setup(e,{slots:t}){let n=f();return()=>c(d,{name:`icon-switch-transition`,appear:n.value},t)}}),{cubicBezierEaseInOut:m}=l;function h({originalTransform:e=``,left:n=0,top:r=0,transition:i=`all .3s ${m} !important`}={}){return[t(`&.icon-switch-transition-enter-from, &.icon-switch-transition-leave-to`,{transform:`${e} scale(0.75)`,left:n,top:r,opacity:0}),t(`&.icon-switch-transition-enter-to, &.icon-switch-transition-leave-from`,{transform:`scale(1) ${e}`,left:n,top:r,opacity:1}),t(`&.icon-switch-transition-enter-active, &.icon-switch-transition-leave-active`,{transformOrigin:`center`,position:`absolute`,left:n,top:r,transition:i})]}var g=t([t(`@keyframes rotator`,`
 0% {
 -webkit-transform: rotate(0deg);
 transform: rotate(0deg);
 }
 100% {
 -webkit-transform: rotate(360deg);
 transform: rotate(360deg);
 }`),n(`base-loading`,`
 position: relative;
 line-height: 0;
 width: 1em;
 height: 1em;
 `,[e(`transition-wrapper`,`
 position: absolute;
 width: 100%;
 height: 100%;
 `,[h()]),e(`placeholder`,`
 position: absolute;
 left: 50%;
 top: 50%;
 transform: translateX(-50%) translateY(-50%);
 `,[h({left:`50%`,top:`50%`,originalTransform:`translateX(-50%) translateY(-50%)`})]),e(`container`,`
 animation: rotator 3s linear infinite both;
 `,[e(`icon`,`
 height: 1em;
 width: 1em;
 `)])])]),_=`1.6s`,v={strokeWidth:{type:Number,default:28},stroke:{type:String,default:void 0},scale:{type:Number,default:1},radius:{type:Number,default:100}},y=o({name:`BaseLoading`,props:Object.assign({clsPrefix:{type:String,required:!0},show:{type:Boolean,default:!0}},v),setup(e){s(`-base-loading`,g,i(e,`clsPrefix`))},render(){let{clsPrefix:e,radius:t,strokeWidth:n,stroke:r,scale:i}=this,a=t/i;return c(`div`,{class:`${e}-base-loading`,role:`img`,"aria-label":`loading`},c(p,null,{default:()=>this.show?c(`div`,{key:`icon`,class:`${e}-base-loading__transition-wrapper`},c(`div`,{class:`${e}-base-loading__container`},c(`svg`,{class:`${e}-base-loading__icon`,viewBox:`0 0 ${2*a} ${2*a}`,xmlns:`http://www.w3.org/2000/svg`,style:{color:r}},c(`g`,null,c(`animateTransform`,{attributeName:`transform`,type:`rotate`,values:`0 ${a} ${a};270 ${a} ${a}`,begin:`0s`,dur:_,fill:`freeze`,repeatCount:`indefinite`}),c(`circle`,{class:`${e}-base-loading__icon`,fill:`none`,stroke:`currentColor`,"stroke-width":n,"stroke-linecap":`round`,cx:a,cy:a,r:t-n/2,"stroke-dasharray":5.67*t,"stroke-dashoffset":18.48*t},c(`animateTransform`,{attributeName:`transform`,type:`rotate`,values:`0 ${a} ${a};135 ${a} ${a};450 ${a} ${a}`,begin:`0s`,dur:_,fill:`freeze`,repeatCount:`indefinite`}),c(`animate`,{attributeName:`stroke-dashoffset`,values:`${5.67*t};${1.42*t};${5.67*t}`,begin:`0s`,dur:_,fill:`freeze`,repeatCount:`indefinite`})))))):c(`div`,{key:`placeholder`,class:`${e}-base-loading__placeholder`},this.$slots)}))}});export{f as a,p as i,v as n,h as r,y as t};