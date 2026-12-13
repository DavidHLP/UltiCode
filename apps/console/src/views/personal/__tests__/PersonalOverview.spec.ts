import { flushPromises, mount } from "@vue/test-utils";
import { createPinia } from "pinia";
import { createI18n } from "vue-i18n";
import { createMemoryHistory, createRouter, RouterView } from "vue-router";
import { expect, it, vi } from "vitest";
import { useAuthStore } from "@/stores/auth";
import { apiGet } from "@/utils/request";
import personal from "@/i18n/locales/zh-CN/personal";
import common from "@/i18n/locales/zh-CN/common";
import submission from "@/i18n/locales/zh-CN/submission";
import PersonalView from "../PersonalView.vue";
import PersonalDashboardView from "@/views/dashboard/PersonalDashboardView.vue";

vi.mock("@/utils/request", () => ({ apiGet: vi.fn() }));

async function openProfile() {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: "/personal", component: PersonalView },
      {
        path: "/problems/:slug/:tab?",
        name: "problem-detail",
        component: { render: () => null },
      },
      { path: "/personal/dashboard", component: PersonalDashboardView },
      { path: "/:pathMatch(.*)*", component: { render: () => null } },
    ],
  });
  const pinia = createPinia();
  useAuthStore(pinia).$patch({ user: { id: "42", username: "lin" } });
  await router.push("/personal");
  const i18n = createI18n({
    legacy: false,
    locale: "zh-CN",
    messages: { "zh-CN": { personal, common, submission } },
    missingWarn: false,
  });
  const wrapper = mount(RouterView, {
    global: { plugins: [pinia, i18n, router] },
  });
  await flushPromises();
  return wrapper;
}

const responses: Record<string, unknown> = {
  "/users/42": { id: "42", username: "lin", name: "林", rank: 42 },
  "/submissions": {
    items: [
      {
        id: "1",
        createdAt: "2026-11-12",
        status: "Accepted",
        problem: { id: 1, slug: "sum", title: "两数之和" },
      },
    ],
  },
  "/users/42/stats": {
    stats: {
      Easy: { count: 1, total: 3 },
      Medium: { count: 0, total: 2 },
      Hard: { count: 0, total: 1 },
    },
    streak: 1,
    totalSolved: 1,
    heatmap: [],
  },
  "/users/42/skills": { skills: [] },
  "/submissions/history": { monthly: [], languages: [] },
  "/submissions/learning-progress": {
    weeklyProgress: [],
    difficultyProgress: [],
  },
};

it("keeps recent submissions on the profile and opens annual trends from there", async () => {
  vi.mocked(apiGet).mockImplementation(async (path) => responses[path]);
  const wrapper = await openProfile();
  try {
    expect(wrapper.get("h1").text()).toBe("林");
    expect(wrapper.get('a[href="/problems/sum"]').text()).toBe("两数之和");
    expect(wrapper.get('a[href="/personal/submissions"]').text()).toContain(
      "查看所有提交",
    );
    expect(wrapper.text()).not.toContain("提交热力图");
    await wrapper.get('a[href="/personal/dashboard"]').trigger("click");
    await flushPromises();
    expect(wrapper.get("h1").text()).toBe("学习概览");
    expect(wrapper.text()).toContain("提交热力图");
    expect(wrapper.text()).toContain("周日");
    expect(wrapper.text()).toContain("提交历史");
    expect(wrapper.text()).toContain("学习进度");
    expect(wrapper.text()).not.toContain("暂无最近活动");
    await wrapper.get('a[href="/personal"]').trigger("click");
    await flushPromises();
    expect(wrapper.text()).toContain("最近活动");
  } finally {
    wrapper.unmount();
  }
});

it("keeps identity and navigation available while recent activity is retried", async () => {
  let unavailable = true;
  vi.mocked(apiGet).mockImplementation(async (path) => {
    if (path === "/submissions" && unavailable) throw new Error("Unavailable");
    return responses[path];
  });
  const wrapper = await openProfile();
  try {
    expect(wrapper.find("h1").text()).toBe("林");
    expect(wrapper.get('[role="alert"]').text()).toContain("提交记录加载失败");
    unavailable = false;
    await wrapper.get('[role="alert"] button').trigger("click");
    await flushPromises();
    expect(wrapper.get('a[href="/problems/sum"]').text()).toBe("两数之和");
  } finally {
    wrapper.unmount();
  }
});

it("can retry missing skill data without losing the annual calendar", async () => {
  let unavailable = true;
  vi.mocked(apiGet).mockImplementation(async (path) => {
    if (path === "/users/42/skills" && unavailable)
      throw new Error("Unavailable");
    return responses[path];
  });
  const wrapper = await openProfile();
  try {
    await wrapper.get('a[href="/personal/dashboard"]').trigger("click");
    await flushPromises();
    expect(wrapper.findAll("time")).toHaveLength(365);
    expect(wrapper.find('[role="alert"]').exists()).toBe(true);
    unavailable = false;
    await wrapper.get('[role="alert"] button').trigger("click");
    await flushPromises();
    expect(wrapper.find('[role="alert"]').exists()).toBe(false);
    expect(wrapper.text()).toContain("解决更多题目以查看您的技能分布");
  } finally {
    wrapper.unmount();
  }
});
