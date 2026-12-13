import { mount } from "@vue/test-utils";
import { ref, nextTick } from "vue";
import { describe, expect, it, vi } from "vitest";
import ProblemSetView from "../ProblemSetView.vue";

const state = ref("expanded");
const isMobile = ref(false);

vi.mock("@ulticode/design-system/ui/sidebar", () => ({
  useSidebar: () => ({ state, isMobile }),
}));
vi.mock("vue-router", () => ({
  useRoute: () => ({ params: {} }),
}));
vi.mock("@/components/problem/ProblemExplorer.vue", () => ({
  default: { template: '<input type="search" />' },
}));
vi.mock("@/components/problem/ProblemSetSidebar.vue", () => ({
  default: { template: '<a href="/problems/daily">Daily</a>' },
}));
vi.mock("@/components/problem/FeaturedBanners.vue", () => ({
  default: { template: '<a href="/lists/1">Featured list</a>' },
}));
vi.mock("vue-i18n", () => ({
  useI18n: () => ({ t: (key: string) => key }),
}));

describe("ProblemSetView", () => {
  it("offers featured lists on demand only when sidebar navigation is unavailable", async () => {
    const wrapper = mount(ProblemSetView);
    expect(wrapper.find('a[href="/lists/1"]').exists()).toBe(false);
    expect(wrapper.text()).not.toContain("problem.banners.collections");

    state.value = "collapsed";
    await nextTick();
    const toggle = wrapper.get("button");
    expect(toggle.text()).toContain("problem.banners.collections");
    await toggle.trigger("click");
    expect(wrapper.get('a[href="/lists/1"]').isVisible()).toBe(true);
    await toggle.trigger("click");
    expect(wrapper.find('a[href="/lists/1"]').exists()).toBe(false);

    state.value = "expanded";
    isMobile.value = true;
    await nextTick();
    expect(wrapper.get("button").attributes("aria-expanded")).toBe("false");
    expect(wrapper.get('a[href="/problems/daily"]').isVisible()).toBe(true);
    expect(wrapper.get('input[type="search"]').isVisible()).toBe(true);
    wrapper.unmount();
  });
});
