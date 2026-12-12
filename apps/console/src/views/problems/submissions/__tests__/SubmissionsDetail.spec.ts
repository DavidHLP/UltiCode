import { flushPromises, mount } from "@vue/test-utils";
import { createMemoryHistory, createRouter } from "vue-router";
import { describe, expect, it, vi } from "vitest";
import type { SubmissionRecord } from "@/types/submission";
import SubmissionsDetail from "../SubmissionsDetail.vue";

vi.mock("@/stores/auth", () => ({
  useAuthStore: () => ({ fetchCurrentUserId: () => "user-1" }),
}));
vi.mock("vue-i18n", async (original) => ({
  ...(await original<typeof import("vue-i18n")>()),
  useI18n: () => ({ t: (key: string) => key }),
}));

const attempt: SubmissionRecord = {
  id: "123",
  problem_id: 7,
  problem: { id: 7, title: "Two Sum", slug: "two-sum" },
  status: "Wrong Answer",
  language: "Python 3",
  created_at: "2026-10-01T12:30:00Z",
  output: "[0, 0]",
  expected_output: "[1, 2]",
  input: "3 2 4",
  runtime: 22,
  memory: 16.3,
};

async function showAttempt(submission = attempt, path = "/submissions/123") {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: "/submissions/:id", name: "submission-detail", component: {} },
      { path: "/problems/:slug/:tab?", name: "problem-detail", component: {} },
    ],
  });
  await router.push(path);
  const wrapper = mount(SubmissionsDetail, {
    props: { submission },
    global: {
      plugins: [router],
      stubs: {
        AgentReviewPanel: { template: "<aside>Review</aside>" },
        SubmissionCodeBlock: true,
      },
    },
  });
  return { wrapper, router };
}

describe("submission result", () => {
  it("identifies the attempt and links back to its problem's code tab", async () => {
    const { wrapper, router } = await showAttempt();
    try {
      const header = wrapper.get("header");
      expect(header.text()).toContain("#7");
      expect(header.text()).toContain("Two Sum");
      expect(header.text()).toContain("Python 3");
      await header.get("a").trigger("click");
      await flushPromises();
      expect(router.currentRoute.value.fullPath).toBe("/problems/two-sum/code");
    } finally {
      wrapper.unmount();
    }
  });

  it("compares even empty output to the expected value before review", async () => {
    const { wrapper } = await showAttempt({ ...attempt, output: "" });
    try {
      const text = wrapper.text();
      expect(text).toContain("submission.run.actualOutput");
      expect(text).toContain("submission.run.expectedOutput");
      expect(text.indexOf("[1, 2]")).toBeGreaterThan(-1);
      expect(text.indexOf("[1, 2]")).toBeLessThan(text.indexOf("Review"));
    } finally {
      wrapper.unmount();
    }
  });
});
