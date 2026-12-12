import { mount } from "@vue/test-utils";
import { describe, expect, it, vi } from "vitest";
import SubmissionsListView from "../SubmissionsListView.vue";

vi.mock("vue-i18n", () => ({
  useI18n: () => ({ t: (key: string) => key }),
}));

describe("SubmissionsListView empty state", () => {
  it("shows empty guidance once inside the table", () => {
    const wrapper = mount(SubmissionsListView, {
      props: {
        submissions: [],
        isLoading: false,
        statusMetaByKey: {},
        isAuthenticated: true,
      },
    });

    expect(wrapper.find("caption").exists()).toBe(false);
    expect(wrapper.text().match(/problem\.submissions\.noSubmissionsDesc/g)).toHaveLength(1);
    expect(wrapper.find("tbody tr").text()).toContain(
      "problem.submissions.noSubmissionsTitle",
    );
  });
});

it("shows runtime and memory with units and opens the selected attempt by button", async () => {
  const submission = {
    id: "23",
    problem_id: 1,
    status: "Accepted" as const,
    language: "Python 3",
    runtime: 0,
    memory: 16.2,
    created_at: "2026-10-01T00:00:00Z",
  };
  const wrapper = mount(SubmissionsListView, {
    props: { submissions: [submission], isLoading: false, statusMetaByKey: {} },
  });

  const row = wrapper.get("tbody tr");
  expect(row.text()).toContain("0 ms");
  expect(row.text()).toContain("16.2 MB");
  await row.get("button").trigger("click");
  expect(wrapper.emitted("select")).toEqual([[submission]]);
});
