import { QueueClient } from "@azure/storage-queue";
import type { EnquiryMessage } from "./enquiry.ts";

export type Enqueue = (message: EnquiryMessage) => Promise<void>;

/**
 * Staging and prod pass `ENQUIRY_QUEUE_URL`: the queue's URL with a SAS that may only **add**
 * messages (made by the Bicep), so a leaked setting can't read anything. Dev passes Azurite's
 * connection string instead, and the queue is created if it's missing.
 */
export function queueFrom(env: NodeJS.ProcessEnv): Enqueue {
  let client: QueueClient;
  let ready: Promise<unknown>;
  if (env.ENQUIRY_QUEUE_URL) {
    client = new QueueClient(env.ENQUIRY_QUEUE_URL);
    ready = Promise.resolve();
  } else if (env.ENQUIRY_QUEUE_CONNECTION_STRING) {
    client = new QueueClient(
      env.ENQUIRY_QUEUE_CONNECTION_STRING,
      env.ENQUIRY_QUEUE_NAME ?? "enquiries",
    );
    ready = client.createIfNotExists();
  } else {
    throw new Error(
      "Set ENQUIRY_QUEUE_URL (a SAS URL) or ENQUIRY_QUEUE_CONNECTION_STRING",
    );
  }

  return async (message) => {
    await ready;
    // timeToLive -1: never expires, so an enquiry waits however long it takes staff to open the CRM
    await client.sendMessage(JSON.stringify(message), {
      messageTimeToLive: -1,
    });
  };
}
