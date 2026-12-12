import i18n from "@/i18n";
import { flushPromises, mount } from "@vue/test-utils";
import { createPinia } from "pinia";
import { expect, it, vi } from "vitest";
import ContestDetailView from "../ContestDetailView.vue";

vi.mock("vue-router", () => ({
  useRoute: () => ({ params: { slug: "weekly" } }),
}));
vi.mock("@/stores/auth", () => ({
  useAuthStore: () => ({ isAuthenticated: false }),
}));
vi.mock("@/api/contest", () => ({
  fetchContestDetail: async () => ({
    id: "1",
    slug: "weekly",
    title: "Weekly",
    status: "RUNNING",
    startTime: new Date(Date.now() - 60000).toISOString(),
    duration: 120,
    participantCount: 123,
  }),
  fetchParticipationStatus: async () => null,
  fetchVirtualSession: async () => null,
  fetchLiveRanking: async () => [],
  getContestProblems: async () => [],
}));

it("opens and focuses the requested live contest panel in either direction", async () => {
  const originalScroll = HTMLElement.prototype.scrollIntoView;
  const scroll = vi.fn();
  HTMLElement.prototype.scrollIntoView = scroll;
  const wrapper = render();
  try {
    await flushPromises();
    for (const [action, content] of [
      ["Live Ranking", "Leaderboard"],
      ["Enter Contest", "Contest Challenges"],
    ]) {
      const button = wrapper
        .findAll("button")
        .find((item) => item.text() === action);
      await button!.trigger("click");
      await new Promise(requestAnimationFrame);
      await flushPromises();
      const panel = wrapper.get('[role="tabpanel"][data-state="active"]');
      expect(panel.text()).toContain(content);
      expect(document.activeElement).toBe(panel.element);
      expect(scroll).toHaveBeenCalled();
      scroll.mockClear();
    }
  } finally {
    HTMLElement.prototype.scrollIntoView = originalScroll;
    wrapper.unmount();
  }
});

function render() {
  i18n.global.locale.value = "en-US";
  return mount(ContestDetailView, {
    attachTo: document.body,
    global: { plugins: [createPinia(), i18n], stubs: { RouterLink: true } },
  });
}

it("shows a single schedule and participant count alongside the live timer", async () => {
  const wrapper = render();
  try {
    await flushPromises();
    expect(wrapper.text().match(/Start Time/g)).toHaveLength(1);
    expect(wrapper.text().match(/Participants/g)).toHaveLength(1);
    expect(wrapper.get('[role="timer"]').text()).toMatch(/01:5[89]:\d{2}/);
  } finally {
    wrapper.unmount();
  }
});
