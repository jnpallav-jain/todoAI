import { initializeApp } from "firebase-admin/app";
import { getFirestore } from "firebase-admin/firestore";
import { HttpsError, onCall } from "firebase-functions/v2/https";
import { defineSecret } from "firebase-functions/params";
import {
  buildTaskDocument,
  fallbackSuggestion,
  rankTasksForWindow
} from "./domain.mjs";

initializeApp();

const db = getFirestore();
const openAiApiKey = defineSecret("OPENAI_API_KEY");

export const suggestTaskDetails = onCall({ secrets: [openAiApiKey] }, async (request) => {
  const uid = requireUser(request);
  const taskText = request.data?.taskText;
  const userContext = request.data?.userContext ?? {};

  try {
    return await suggestWithOpenAI({ taskText, userContext, uid, apiKey: openAiApiKey.value() });
  } catch (error) {
    console.warn("Falling back to deterministic suggestion", error.message);
    return fallbackSuggestion(taskText, userContext);
  }
});

export const rankTasksForFreeTime = onCall({ secrets: [openAiApiKey] }, async (request) => {
  const uid = requireUser(request);
  const window = request.data?.window;
  const currentLocation = request.data?.currentLocation ?? null;

  if (!window?.start || !window?.end) {
    throw new HttpsError("invalid-argument", "window.start and window.end are required");
  }

  const snapshot = await db
    .collection("users")
    .doc(uid)
    .collection("tasks")
    .where("status", "!=", "done")
    .get();

  const tasks = snapshot.docs.map((doc) => ({ id: doc.id, ...doc.data() }));
  return {
    recommendations: rankTasksForWindow(tasks, window, currentLocation)
  };
});

export const confirmTaskSuggestion = onCall(async (request) => {
  const uid = requireUser(request);
  const taskId = request.data?.taskId;
  const acceptedSuggestion = request.data?.acceptedSuggestion;

  try {
    const task = buildTaskDocument(uid, taskId, acceptedSuggestion);
    await db
      .collection("users")
      .doc(uid)
      .collection("tasks")
      .doc(task.id)
      .set(task, { merge: true });
    return { task };
  } catch (error) {
    throw new HttpsError("invalid-argument", error.message);
  }
});

function requireUser(request) {
  const uid = request.auth?.uid;
  if (!uid) {
    throw new HttpsError("unauthenticated", "Sign in is required");
  }
  return uid;
}

async function suggestWithOpenAI({ taskText, userContext, uid, apiKey }) {
  if (!apiKey) {
    throw new Error("OPENAI_API_KEY is not configured");
  }

  const response = await fetch("https://api.openai.com/v1/responses", {
    method: "POST",
    headers: {
      Authorization: `Bearer ${apiKey}`,
      "Content-Type": "application/json"
    },
    body: JSON.stringify({
      model: process.env.OPENAI_MODEL || "gpt-4.1-mini",
      user: uid,
      instructions:
        "You help schedule personal tasks. Return only structured JSON. Infer practical schedule, duration, priority, and location. Prefer asking for confirmation in the client, not in your output.",
      input: JSON.stringify({ taskText, userContext }),
      text: {
        format: {
          type: "json_schema",
          name: "task_suggestion",
          strict: true,
          schema: {
            type: "object",
            additionalProperties: false,
            required: [
              "title",
              "notes",
              "scheduledStart",
              "scheduledEnd",
              "estimatedMinutes",
              "priority",
              "locationText",
              "placeId",
              "coordinates",
              "aiReason",
              "aiConfidence"
            ],
            properties: {
              title: { type: "string" },
              notes: { type: "string" },
              scheduledStart: { type: "string" },
              scheduledEnd: { type: "string" },
              estimatedMinutes: { type: "number" },
              priority: { type: "string", enum: ["low", "medium", "high"] },
              locationText: { type: "string" },
              placeId: { type: ["string", "null"] },
              coordinates: {
                anyOf: [
                  {
                    type: "object",
                    additionalProperties: false,
                    required: ["latitude", "longitude"],
                    properties: {
                      latitude: { type: "number" },
                      longitude: { type: "number" }
                    }
                  },
                  { type: "null" }
                ]
              },
              aiReason: { type: "string" },
              aiConfidence: { type: "number" }
            }
          }
        }
      }
    })
  });

  if (!response.ok) {
    throw new Error(`OpenAI request failed: ${response.status}`);
  }

  const payload = await response.json();
  const text = extractOutputText(payload);
  if (!text) {
    throw new Error("OpenAI response did not include output text");
  }
  return JSON.parse(text);
}

function extractOutputText(payload) {
  for (const item of payload.output ?? []) {
    for (const content of item.content ?? []) {
      if (content.type === "output_text" && content.text) {
        return content.text;
      }
    }
  }
  return payload.output_text ?? null;
}

