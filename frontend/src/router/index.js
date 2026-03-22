import { createRouter, createWebHistory } from "vue-router";
import { useAuthStore } from "../stores/auth";
import PublicLayout from "../views/PublicLayout.vue";
import AdminLayout from "../views/AdminLayout.vue";
import CharacterListPage from "../views/CharacterListPage.vue";
import CharacterDetailPage from "../views/CharacterDetailPage.vue";
import AdminLoginPage from "../views/AdminLoginPage.vue";
import AdminCharactersPage from "../views/AdminCharactersPage.vue";
import AdminCrawlerPage from "../views/AdminCrawlerPage.vue";

const router = createRouter({
  history: createWebHistory(),
  routes: [
    {
      path: "/",
      component: PublicLayout,
      children: [
        { path: "", redirect: "/characters" },
        { path: "characters", component: CharacterListPage },
        { path: "characters/:slug", component: CharacterDetailPage },
      ],
    },
    { path: "/admin/login", component: AdminLoginPage },
    {
      path: "/admin",
      component: AdminLayout,
      meta: { requiresAuth: true },
      children: [
        { path: "", redirect: "/admin/characters" },
        { path: "characters", component: AdminCharactersPage },
        { path: "crawler", component: AdminCrawlerPage },
      ],
    },
  ],
});

router.beforeEach((to, from, next) => {
  const auth = useAuthStore();
  if (to.meta.requiresAuth && !auth.token) {
    next("/admin/login");
    return;
  }
  next();
});

export default router;

