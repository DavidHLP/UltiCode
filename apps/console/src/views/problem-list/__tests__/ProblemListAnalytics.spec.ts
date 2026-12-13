import { mount } from "@vue/test-utils";
import { createI18n } from "vue-i18n";
import { expect, it } from "vitest";
import problem from "@/i18n/locales/en-US/problem";
import ProblemListAnalytics from "../ProblemListAnalytics.vue";

it("pairs each status with its count and reveals difficulty totals on demand", async () => {
  const base = { title: "Sum", slug: "sum", acceptance_rate: 50, tags: [] };
  const wrapper = mount(ProblemListAnalytics, {
    props: {
      problems: [
        { ...base, id: 1, difficulty: "EASY", status: "solved" },
        { ...base, id: 2, difficulty: "EASY", status: "attempted" },
        { ...base, id: 3, difficulty: "MEDIUM" },
        { ...base, id: 4, difficulty: "HARD" },
      ],
    },
    global: {
      plugins: [
        createI18n({
          legacy: false,
          locale: "en-US",
          messages: { "en-US": { problem } },
        }),
      ],
    },
  });
  expect(wrapper.text()).toContain("25%");
  expect(
    wrapper
      .findAll("dt")
      .map((term) => [
        term.text(),
        term.element.nextElementSibling?.textContent,
      ]),
  ).toEqual([
    ["Solved", "1"],
    ["Attempted", "1"],
    ["Todo", "2"],
  ]);
  const toggle = wrapper.get("button");
  expect(toggle.text()).toContain("Difficulty");
  expect(toggle.attributes("aria-expanded")).toBe("false");
  await toggle.trigger("click");
  expect(toggle.attributes("aria-expanded")).toBe("true");
  expect(wrapper.text()).toMatch(/Easy\s*1\s*\/\s*2/);
  wrapper.unmount();
});
