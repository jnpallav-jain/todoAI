import test from "node:test";
import assert from "node:assert/strict";
import {
  buildTaskDocument,
  fallbackSuggestion,
  rankTasksForWindow
} from "../src/domain.mjs";

test("fallbackSuggestion infers a practical task suggestion", () => {
  const now = new Date("2026-05-28T14:00:00.000Z");
  const suggestion = fallbackSuggestion("urgent call dentist tomorrow morning at Downtown Clinic", {}, now);

  assert.equal(suggestion.priority, "high");
  assert.equal(suggestion.estimatedMinutes, 20);
  assert.match(suggestion.locationText, /Downtown Clinic/);
  assert.match(suggestion.scheduledStart, /^2026-05-29/);
});

test("rankTasksForWindow sorts available tasks by fit and priority", () => {
  const tasks = [
    {
      id: "low",
      title: "Read article",
      status: "open",
      estimatedMinutes: 90,
      priority: "low",
      locationText: "Any suitable location"
    },
    {
      id: "high",
      title: "Pick up medicine",
      status: "open",
      estimatedMinutes: 25,
      priority: "high",
      locationText: "pharmacy"
    },
    {
      id: "done",
      title: "Completed",
      status: "done",
      estimatedMinutes: 10,
      priority: "high"
    }
  ];

  const recommendations = rankTasksForWindow(tasks, {
    start: "2026-05-28T15:00:00.000Z",
    end: "2026-05-28T16:00:00.000Z",
    locationContext: "pharmacy"
  });

  assert.equal(recommendations[0].taskId, "high");
  assert.equal(recommendations.some((item) => item.taskId === "done"), false);
});

test("buildTaskDocument normalizes accepted suggestions", () => {
  const task = buildTaskDocument("user-1", "task-1", {
    title: "Buy groceries",
    estimatedMinutes: "35",
    priority: "medium"
  });

  assert.equal(task.id, "task-1");
  assert.equal(task.userId, "user-1");
  assert.equal(task.estimatedMinutes, 35);
  assert.equal(task.status, "open");
});

