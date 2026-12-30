import { createApp, h } from 'vue'
import { LazyMotion, domAnimation } from 'motion-v'
import App from './App.vue'
import 'element-plus/dist/index.css'
import './style.css'
createApp({
  render: () => h(LazyMotion, { features: domAnimation }, () => h(App)),
}).mount('#app')
