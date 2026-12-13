import { mount, flushPromises } from "@vue/test-utils";
import { createMemoryHistory, createRouter, RouterView } from "vue-router";
import { createPinia, setActivePinia } from "pinia";
import { beforeEach, describe, expect, it, vi } from "vitest";
import ContestBrowseView from "../ContestBrowseView.vue";
import { useContestBrowseStore } from "@/stores/contestBrowse";
import {
  fetchPastContests,
  fetchRunningContests,
  fetchUpcomingContests,
} from "@/api/contest";
import type { ContestListItem, PaginatedResult } from "@/types/contest";

vi.mock("vue-i18n", async (importOriginal) => ({
  ...(await importOriginal<typeof import("vue-i18n")>()),
  useI18n: () => ({ t: (key: string) => key }),
}));
vi.mock("@/api/contest", () => ({
  fetchPastContests: vi.fn(),
  fetchRunningContests: vi.fn(),
  fetchUpcomingContests: vi.fn(),
}));
const emptyPage: PaginatedResult<ContestListItem> = {
  items: [],
  total: 0,
  page: 1,
  pageSize: 10,
  totalPages: 0,
};
const cachedContest = {
  id: "cached",
  slug: "cached",
  title: "Cached contest",
} as ContestListItem;
function browseRouter() {
  return createRouter({
    history: createMemoryHistory(),
    routes: [
      {
        path: "/contest/browse",
        name: "contest-browse",
        component: ContestBrowseView,
      },
      {
        path: "/contest/browse/past",
        name: "contest-browse-past",
        component: ContestBrowseView,
        props: { initialTab: "finished" },
      },
      { path: "/contest/past", redirect: { name: "contest-browse-past" } },
    ],
  });
}

async function render(tab = "ongoing") {
  const router = browseRouter();
  await router.push({ name: "contest-browse", query: { tab } });
  return mount(ContestBrowseView, {
    global: {
      plugins: [router],
      stubs: {
        ContestCard: {
          props: ["contest"],
          template: '<div data-testid="contest-card">{{ contest.title }}</div>',
        },
      },
    },
  });
}
beforeEach(() => {
  setActivePinia(createPinia());
  vi.mocked(fetchRunningContests).mockReset().mockResolvedValue(emptyPage);
  vi.mocked(fetchUpcomingContests).mockReset().mockResolvedValue(emptyPage);
  vi.mocked(fetchPastContests).mockReset().mockResolvedValue(emptyPage);
});

describe("ContestBrowseView read failures", () => {
  it.each(["ongoing", "upcoming"])(
    "reports and retries %s without success empty state or remounting tabs",
    async (tab) => {
      vi.mocked(fetchRunningContests).mockRejectedValueOnce(
        new Error("offline"),
      );
      const wrapper = await render(tab);
      try {
        await flushPromises();
        expect(wrapper.get('[role="alert"]').text()).toContain(
          "contest.list.loadError",
        );
        expect(wrapper.text()).not.toContain("contest.list.noContests");
        const control = wrapper.findAll('[role="tab"]')[0]!.element;
        let finish!: (value: PaginatedResult<ContestListItem>) => void;
        vi.mocked(fetchRunningContests).mockReturnValueOnce(
          new Promise((resolve) => {
            finish = resolve;
          }),
        );
        await wrapper.get('[role="alert"] button').trigger("click");
        await flushPromises();
        expect(wrapper.findAll('[role="tab"]')[0]!.element).toBe(control);
        finish(emptyPage);
        await flushPromises();
        expect(wrapper.find('[role="alert"]').exists()).toBe(false);
        expect(
          wrapper.get('[role="tabpanel"][data-state="active"]').text(),
        ).toContain("contest.list.noContests");
        expect(fetchRunningContests).toHaveBeenCalledTimes(2);
        expect(fetchPastContests).toHaveBeenCalledTimes(1);
      } finally {
        wrapper.unmount();
      }
    },
  );

  it.each([false, true])(
    "hides past success content and pagination on failure (cached=%s)",
    async (cached) => {
      const store = useContestBrowseStore();
      if (cached) {
        store.pastContests = [cachedContest];
        store.pastContestsTotal = 21;
      }
      vi.mocked(fetchPastContests).mockRejectedValueOnce(new Error("offline"));
      const wrapper = await render("finished");
      try {
        await flushPromises();
        expect(wrapper.get('[role="alert"]').text()).toContain(
          "contest.list.loadError",
        );
        expect(wrapper.text()).not.toContain("contest.list.noContests");
        expect(wrapper.find('[data-testid="contest-card"]').exists()).toBe(
          false,
        );
        expect(wrapper.text()).not.toContain("common.pagination.nextPage");
        await wrapper.get('[role="alert"] button').trigger("click");
        await flushPromises();
        expect(wrapper.find('[role="alert"]').exists()).toBe(false);
        expect(wrapper.text()).toContain("contest.list.noFinishedHint");
        expect(fetchPastContests).toHaveBeenCalledTimes(2);
        expect(fetchRunningContests).toHaveBeenCalledTimes(1);
      } finally {
        wrapper.unmount();
      }
    },
  );

  it("keeps successful past results available when the other list fails", async () => {
    vi.mocked(fetchRunningContests).mockRejectedValueOnce(new Error("offline"));
    vi.mocked(fetchPastContests).mockResolvedValueOnce({
      ...emptyPage,
      items: [cachedContest],
      total: 1,
    });
    const wrapper = await render("finished");
    try {
      await flushPromises();
      expect(wrapper.find('[role="alert"]').exists()).toBe(false);
      expect(wrapper.get('[data-testid="contest-card"]').text()).toBe(
        "Cached contest",
      );
    } finally {
      wrapper.unmount();
    }
  });

  it("waits for both initial reads before exposing retry controls", async () => {
    let finish!: (value: PaginatedResult<ContestListItem>) => void;
    vi.mocked(fetchPastContests).mockReturnValueOnce(
      new Promise((resolve) => {
        finish = resolve;
      }),
    );
    vi.mocked(fetchRunningContests).mockRejectedValueOnce(new Error("offline"));
    const wrapper = await render();
    try {
      await flushPromises();
      expect(wrapper.find('[role="tab"]').exists()).toBe(false);
      finish(emptyPage);
      await flushPromises();
      expect(wrapper.findAll('[role="tab"]')).toHaveLength(3);
      expect(wrapper.find('[role="alert"]').exists()).toBe(true);
    } finally {
      finish(emptyPage);
      wrapper.unmount();
    }
  });
});

it("returns to finished contests on repeated history navigation", async () => {
  const router = browseRouter();
  await router.push("/contest/past");
  const wrapper = mount(RouterView, { global: { plugins: [router] } });
  try {
    await flushPromises();
    expect(wrapper.text()).toContain("contest.list.noFinishedHint");
    await wrapper
      .findAll('[role="tab"]')[0]!
      .trigger("mousedown", { button: 0 });
    await flushPromises();
    expect(wrapper.text()).toContain("contest.list.noContestsHint");
    await router.push("/contest/past");
    await flushPromises();
    expect(wrapper.get('[role="tab"][aria-selected="true"]').text()).toContain(
      "contest.list.finished",
    );
    expect(wrapper.text()).toContain("contest.list.noFinishedHint");
  } finally {
    wrapper.unmount();
  }
});

it("labels history pagination in the active locale", async () => {
  vi.mocked(fetchPastContests).mockResolvedValueOnce({
    ...emptyPage,
    items: [cachedContest],
    total: 21,
    totalPages: 3,
  });
  const wrapper = await render("finished");
  try {
    await flushPromises();
    expect(wrapper.text()).toContain("common.pagination.previousPage");
    expect(wrapper.text()).toContain("common.pagination.nextPage");
  } finally {
    wrapper.unmount();
  }
});
