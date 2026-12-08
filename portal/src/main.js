import { createApp } from "vue";
import ElementPlus from "element-plus";
import zhCn from "element-plus/es/locale/lang/zh-cn";
import "element-plus/dist/index.css";
import App from "./App.vue";
import router from "./router";
import "./styles/main.css";
import { installAuthSync } from "./utils/authSync";

// 登录态存 localStorage，其他标签页换号/退出时本页跟随刷新
installAuthSync();

createApp(App).use(router).use(ElementPlus, { locale: zhCn }).mount("#app");
