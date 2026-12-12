import { flushPromises, mount } from "@vue/test-utils";
import { createMemoryHistory, createRouter } from "vue-router";
import { describe, expect, it, vi } from "vitest";
import { apiGet } from "@/utils/request";
import SubmissionsDetailView from "@/views/submissions/SubmissionsDetailView.vue";
import { mapSubmission } from "@/api/projection";
import type { SubmissionRecord } from "@/types/submission";
import SubmissionsDetail from "../SubmissionsDetail.vue";

vi.mock("@/utils/request", () => ({ apiGet: vi.fn(), apiPost: vi.fn() }));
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
  runtime: 22,
  memory: 16.3,
};

async function submissionRouter() {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: "/submissions/:id", name: "submission-detail", component: {} },
      { path: "/problems/:slug/:tab?", name: "problem-detail", component: {} },
    ],
  });
  await router.push("/submissions/123");
  return router;
}

async function showAttempt(submission = attempt) {
  const router = await submissionRouter();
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

  it("provides one main landmark on the standalone route", async () => {
    vi.mocked(apiGet).mockResolvedValueOnce(attempt).mockResolvedValueOnce([]);
    const wrapper = mount(SubmissionsDetailView, {
      global: {
        plugins: [await submissionRouter()],
        stubs: { AgentReviewPanel: true, SubmissionCodeBlock: true },
      },
    });
    try {
      await flushPromises();
      expect(wrapper.findAll("main")).toHaveLength(1);
      expect(wrapper.get("main h1").text()).toContain("Two Sum");
    } finally {
      wrapper.unmount();
    }
  });

  it("distinguishes missing sample data from an empty expected output", async () => {
    const record = {
      ...attempt,
      tests: [{ status: "Wrong Answer", expectedOutput: "private sample" }],
    };
    const { wrapper } = await showAttempt(mapSubmission(record));
    try {
      expect(wrapper.text()).toContain(
        "problem.submissions.detailsNotAvailable",
      );
      expect(wrapper.find("dl").exists()).toBe(false);
      expect(wrapper.text()).not.toContain("private sample");

      await wrapper.setProps({
        submission: mapSubmission({ ...record, expectedOutput: "" }),
      });
      expect(wrapper.findAll("dt").map((term) => term.text())).toEqual([
        "submission.run.expectedOutput",
      ]);
      expect(wrapper.get("dd").text()).toBe("submission.details.empty");
      expect(wrapper.text()).not.toContain(
        "problem.submissions.detailsNotAvailable",
      );
    } finally {
      wrapper.unmount();
    }
  });

  it.each(["expectedOutput", "expected_output"])(
    "compares empty output with top-level %s before review",
    async (field) => {
      const { wrapper } = await showAttempt(
        mapSubmission({
          ...attempt,
          output: "",
          input: "3 2 4",
          [field]: "[1, 2]",
        }),
      );
      try {
        const text = wrapper.text();
        expect(text).toContain("3 2 4");
        expect(text).toContain("submission.run.actualOutput");
        expect(text).toContain("submission.details.empty");
        expect(text).toContain("submission.run.expectedOutput");
        expect(text.indexOf("[1, 2]")).toBeGreaterThan(-1);
        expect(text.indexOf("[1, 2]")).toBeLessThan(text.indexOf("Review"));
      } finally {
        wrapper.unmount();
      }
    },
  );
});
