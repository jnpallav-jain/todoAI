const DEFAULT_DURATION_MINUTES = 45;

export function startOfLocalDay(date = new Date()) {
  return new Date(date.getFullYear(), date.getMonth(), date.getDate());
}

export function addDays(date, days) {
  const result = new Date(date);
  result.setDate(result.getDate() + days);
  return result;
}

export function parseDateScope(scope, now = new Date()) {
  const start = startOfLocalDay(now);
  if (scope === "tomorrow") {
    const tomorrow = addDays(start, 1);
    return { start: tomorrow, end: addDays(tomorrow, 1) };
  }
  if (scope === "today") {
    return { start, end: addDays(start, 1) };
  }
  return { start, end: addDays(start, 2) };
}

export function normalizeTaskText(taskText) {
  return String(taskText ?? "").replace(/\s+/g, " ").trim();
}

export function fallbackSuggestion(taskText, userContext = {}, now = new Date()) {
  const text = normalizeTaskText(taskText);
  if (!text) {
    throw new Error("taskText is required");
  }

  const lower = text.toLowerCase();
  const priority = lower.includes("urgent") || lower.includes("today") ? "high" : "medium";
  const estimatedMinutes = lower.includes("quick") || lower.includes("call") ? 20 : DEFAULT_DURATION_MINUTES;
  const scheduledStart = inferScheduledStart(lower, now);
  const scheduledEnd = new Date(scheduledStart.getTime() + estimatedMinutes * 60 * 1000);

  return {
    title: titleFromText(text),
    notes: text,
    scheduledStart: scheduledStart.toISOString(),
    scheduledEnd: scheduledEnd.toISOString(),
    estimatedMinutes,
    priority,
    locationText: inferLocation(text, userContext),
    placeId: null,
    coordinates: null,
    aiReason: "Suggested from task wording, urgency, and the requested planning window.",
    aiConfidence: 0.62
  };
}

export function rankTasksForWindow(tasks, window, currentLocation = null, now = new Date()) {
  const start = new Date(window?.start ?? now);
  const end = new Date(window?.end ?? addDays(start, 1));
  const availableMinutes = Math.max(0, Math.floor((end.getTime() - start.getTime()) / 60000));

  return [...tasks]
    .filter((task) => task.status !== "done")
    .map((task) => {
      const estimatedMinutes = Number(task.estimatedMinutes ?? DEFAULT_DURATION_MINUTES);
      const scheduledStart = task.scheduledStart ? new Date(task.scheduledStart) : null;
      const fitsDuration = estimatedMinutes <= availableMinutes || availableMinutes === 0;
      const fitsDate = !scheduledStart || (scheduledStart >= start && scheduledStart <= end);
      const locationScore = scoreLocation(task, window, currentLocation);
      const priorityScore = priorityValue(task.priority);
      const dateScore = fitsDate ? 30 : 0;
      const durationScore = fitsDuration ? 25 : -20;
      const score = priorityScore + dateScore + durationScore + locationScore;

      return {
        task,
        score,
        fits: score > 0,
        reason: recommendationReason({ task, fitsDate, fitsDuration, availableMinutes, locationScore })
      };
    })
    .filter((item) => item.fits)
    .sort((a, b) => b.score - a.score)
    .map(({ task, score, reason }) => ({
      taskId: task.id,
      title: task.title,
      scheduledStart: task.scheduledStart ?? null,
      scheduledEnd: task.scheduledEnd ?? null,
      estimatedMinutes: task.estimatedMinutes ?? DEFAULT_DURATION_MINUTES,
      priority: task.priority ?? "medium",
      locationText: task.locationText ?? "Any suitable location",
      coordinates: task.coordinates ?? null,
      score,
      reason
    }));
}

export function buildTaskDocument(userId, taskId, acceptedSuggestion, existing = {}) {
  const now = new Date().toISOString();
  const id = taskId || existing.id || crypto.randomUUID();
  const title = normalizeTaskText(acceptedSuggestion?.title || existing.title);
  if (!title) {
    throw new Error("title is required");
  }

  return {
    id,
    userId,
    title,
    notes: acceptedSuggestion?.notes ?? existing.notes ?? "",
    status: acceptedSuggestion?.status ?? existing.status ?? "open",
    scheduledStart: acceptedSuggestion?.scheduledStart ?? existing.scheduledStart ?? null,
    scheduledEnd: acceptedSuggestion?.scheduledEnd ?? existing.scheduledEnd ?? null,
    estimatedMinutes: Number(acceptedSuggestion?.estimatedMinutes ?? existing.estimatedMinutes ?? DEFAULT_DURATION_MINUTES),
    priority: acceptedSuggestion?.priority ?? existing.priority ?? "medium",
    locationText: acceptedSuggestion?.locationText ?? existing.locationText ?? "",
    placeId: acceptedSuggestion?.placeId ?? existing.placeId ?? null,
    coordinates: acceptedSuggestion?.coordinates ?? existing.coordinates ?? null,
    aiReason: acceptedSuggestion?.aiReason ?? existing.aiReason ?? "",
    aiConfidence: Number(acceptedSuggestion?.aiConfidence ?? existing.aiConfidence ?? 0),
    createdAt: existing.createdAt ?? now,
    updatedAt: now
  };
}

function inferScheduledStart(lower, now) {
  const base = new Date(now);
  if (lower.includes("tomorrow")) {
    base.setDate(base.getDate() + 1);
    base.setHours(10, 0, 0, 0);
    return base;
  }
  if (lower.includes("morning")) {
    base.setHours(9, 0, 0, 0);
    return base;
  }
  if (lower.includes("evening")) {
    base.setHours(18, 0, 0, 0);
    return base;
  }
  base.setHours(Math.max(base.getHours() + 1, 10), 0, 0, 0);
  return base;
}

function titleFromText(text) {
  const firstSentence = text.split(/[.!?]/)[0].trim();
  return firstSentence.length > 70 ? `${firstSentence.slice(0, 67)}...` : firstSentence;
}

function inferLocation(text, userContext) {
  const locationContext = normalizeTaskText(userContext?.locationContext);
  if (locationContext) {
    return locationContext;
  }
  const atMatch = text.match(/\bat\s+([^,.]+)/i);
  if (atMatch?.[1]) {
    return atMatch[1].trim();
  }
  return "Any suitable location";
}

function priorityValue(priority) {
  if (priority === "high") return 40;
  if (priority === "low") return 10;
  return 25;
}

function scoreLocation(task, window, currentLocation) {
  const taskLocation = normalizeTaskText(task.locationText).toLowerCase();
  const windowLocation = normalizeTaskText(window?.locationContext).toLowerCase();
  if (!taskLocation || taskLocation === "any suitable location") return 8;
  if (windowLocation && taskLocation.includes(windowLocation)) return 20;
  if (currentLocation && task.coordinates) return 12;
  return 5;
}

function recommendationReason({ task, fitsDate, fitsDuration, availableMinutes, locationScore }) {
  const parts = [];
  if (fitsDate) parts.push("matches the selected date window");
  if (fitsDuration) parts.push(`fits within ${availableMinutes || task.estimatedMinutes || DEFAULT_DURATION_MINUTES} minutes`);
  if (locationScore >= 12) parts.push("has useful location context");
  if (parts.length === 0) return "This task is a reasonable fit for the available time.";
  return `Recommended because it ${parts.join(", ")}.`;
}

