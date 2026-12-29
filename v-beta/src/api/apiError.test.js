import { readApiError } from "./apiError";

function bodyResponse(body) {
  return {
    text: async () => body,
  };
}

describe("readApiError", () => {
  it("returns the envelope message", async () => {
    const response = bodyResponse(
      JSON.stringify({
        code: "CONFLICT",
        message: "Report already exists",
        status: 409,
        path: "/api/report/create",
        timestamp: "2026-12-28T17:43:00Z",
      }),
    );
    await expect(readApiError(response, "Failed to submit report")).resolves.toBe(
      "Report already exists",
    );
  });

  it("falls back to a legacy error field", async () => {
    const response = bodyResponse(JSON.stringify({ error: "Appeal already exists" }));
    await expect(readApiError(response, "Failed to submit appeal")).resolves.toBe(
      "Appeal already exists",
    );
  });

  it("returns plain text when the body is not JSON", async () => {
    const response = bodyResponse("Report not found");
    await expect(readApiError(response, "Failed to load reports")).resolves.toBe(
      "Report not found",
    );
  });

  it("uses the caller fallback when the body is empty", async () => {
    const response = bodyResponse("   ");
    await expect(readApiError(response, "Failed to load reports: 500")).resolves.toBe(
      "Failed to load reports: 500",
    );
  });

  it("returns invalid JSON as plain text", async () => {
    const response = bodyResponse("{not-json");
    await expect(readApiError(response, "Failed to load reports")).resolves.toBe(
      "{not-json",
    );
  });

  it("returns JSON without a message or error field as plain text", async () => {
    const response = bodyResponse(JSON.stringify({ code: "CONFLICT" }));
    await expect(readApiError(response, "Failed to submit report")).resolves.toBe(
      JSON.stringify({ code: "CONFLICT" }),
    );
  });

  it("returns a JSON array body as plain text", async () => {
    const response = bodyResponse(JSON.stringify(["nope"]));
    await expect(readApiError(response, "Failed to submit report")).resolves.toBe(
      JSON.stringify(["nope"]),
    );
  });

  it("caps displayed text at 200 characters", async () => {
    const message = "x".repeat(240);
    const response = bodyResponse(
      JSON.stringify({
        code: "VALIDATION_ERROR",
        message,
        status: 400,
        path: "/api/report/create",
        timestamp: "2026-12-28T17:43:00Z",
      }),
    );
    await expect(readApiError(response, "fallback")).resolves.toBe("x".repeat(200));
  });

  it("uses the caller fallback when the body cannot be read", async () => {
    const response = {
      text: async () => {
        throw new Error("body already consumed");
      },
    };
    await expect(readApiError(response, "Failed to load reports: 500")).resolves.toBe(
      "Failed to load reports: 500",
    );
  });
});
