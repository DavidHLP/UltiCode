import { createPinia, setActivePinia } from "pinia";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { apiGet } from "@/utils/request";
import { useContestDetailStore } from "@/stores/contestDetail";

vi.mock("@/utils/request", () => ({ apiGet: vi.fn() }));

const missing = { id: "a", contestId: "c", problemId: 1, problemIndex: "A" };
const first = { ...missing, slug: "one" };
const second = {
  id: "b",
  contestId: "c",
  problemId: 2,
  problemIndex: "B",
  slug: "two",
};

describe("contest problem cache", () => {
  beforeEach(() => {
    setActivePinia(createPinia());
    vi.mocked(apiGet).mockReset();
  });

  it("retains unavailable rows and restores links on the next visit", async () => {
    vi.mocked(apiGet)
      .mockResolvedValueOnce([missing])
      .mockResolvedValueOnce([first]);
    const store = useContestDetailStore();

    await store.loadProblems("weekly");
    expect(store.contestProblems.get("weekly")).toMatchObject([
      { ...missing, slug: "" },
    ]);
    expect(apiGet).toHaveBeenCalledTimes(1);

    await store.loadProblems("weekly");
    expect(store.contestProblems.get("weekly")).toMatchObject([first]);
    expect(await store.loadProblems("weekly")).toMatchObject([first]);
    expect(apiGet).toHaveBeenCalledTimes(2);
  });

  it("rechecks a partial list only on demand, even during a persistent outage", async () => {
    vi.mocked(apiGet).mockResolvedValue([missing, second]);
    const store = useContestDetailStore();

    for (let visit = 1; visit <= 3; visit++) {
      expect(await store.loadProblems("weekly")).toMatchObject([
        { ...missing, slug: "" },
        second,
      ]);
      expect(apiGet).toHaveBeenCalledTimes(visit);
    }
  });

  it("keeps empty and complete lists cached by contest", async () => {
    vi.mocked(apiGet).mockResolvedValueOnce([]).mockResolvedValueOnce([first]);
    const store = useContestDetailStore();

    for (let visit = 0; visit < 2; visit++) {
      expect(await store.loadProblems("empty")).toEqual([]);
      expect(await store.loadProblems("weekly")).toMatchObject([first]);
    }
    expect(apiGet).toHaveBeenCalledTimes(2);
  });

  it("propagates a refused refresh without inventing links or retrying", async () => {
    vi.mocked(apiGet)
      .mockResolvedValueOnce([missing])
      .mockRejectedValueOnce(new Error("Forbidden"));
    const store = useContestDetailStore();
    await store.loadProblems("weekly");

    await expect(store.loadProblems("weekly")).rejects.toThrow("Forbidden");
    expect(store.contestProblems.get("weekly")).toMatchObject([
      { ...missing, slug: "" },
    ]);
    expect(apiGet).toHaveBeenCalledTimes(2);
  });
});
