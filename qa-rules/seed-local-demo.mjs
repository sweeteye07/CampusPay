/**
 * Seeds the local Firebase emulators with a small, realistic CampusPay demo.
 *
 * Nothing here talks to a live Firebase project. It uses the Auth emulator
 * REST API on 127.0.0.1:9099 and the Firestore emulator admin REST API on
 * 127.0.0.1:8080. Start the emulators first:
 *
 *   firebase.cmd emulators:start --only auth,firestore --project campuspay-29c8a
 *   node qa-rules/seed-local-demo.mjs
 *
 * Demo logins (both password: campus123):
 *   arun@campuspay.test   student with credits and a few months of spending
 *   riya@campuspay.test   second student, useful for testing a transfer
 */

const PROJECT = process.env.FIREBASE_PROJECT || 'campuspay-29c8a';
const AUTH_HOST = process.env.FIREBASE_AUTH_EMULATOR_HOST || '127.0.0.1:9099';
const FIRESTORE_HOST =
    process.env.FIRESTORE_EMULATOR_HOST || '127.0.0.1:8080';
const API_KEY = 'local-demo-key';
const PASSWORD = 'campus123';

const people = [
  { name: 'Arun', email: 'arun@campuspay.test', credits: 800 },
  { name: 'Riya', email: 'riya@campuspay.test', credits: 100 },
];

function string(value) {
  return { stringValue: value };
}

function integer(value) {
  return { integerValue: String(value) };
}

function bool(value) {
  return { booleanValue: value };
}

function timestamp(value) {
  return { timestampValue: new Date(value).toISOString() };
}

function map(values) {
  const fields = {};
  for (const [key, value] of Object.entries(values)) {
    fields[key] = integer(value);
  }
  return { mapValue: { fields } };
}

async function readJson(response) {
  const text = await response.text();
  if (!text) {
    return null;
  }
  try {
    return JSON.parse(text);
  } catch {
    return { raw: text };
  }
}

async function authUser(person) {
  const base = `http://${AUTH_HOST}/identitytoolkit.googleapis.com/v1/accounts`;
  const payload = {
    email: person.email,
    password: PASSWORD,
    returnSecureToken: true,
  };
  const signUp = await fetch(`${base}:signUp?key=${API_KEY}`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(payload),
  });
  const created = await readJson(signUp);
  if (signUp.ok) {
    return created.localId;
  }
  if (created?.error?.message !== 'EMAIL_EXISTS') {
    throw new Error(`Could not create ${person.email}: ` +
        `${created?.error?.message || signUp.status}`);
  }
  const signIn = await fetch(`${base}:signInWithPassword?key=${API_KEY}`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(payload),
  });
  const signedIn = await readJson(signIn);
  if (!signIn.ok) {
    throw new Error(`Could not sign in ${person.email}: ` +
        `${signedIn?.error?.message || signIn.status}`);
  }
  return signedIn.localId;
}

async function patchDocument(path, fields) {
  const url = `http://${FIRESTORE_HOST}/v1/projects/${PROJECT}` +
      `/databases/(default)/documents/${path}`;
  const response = await fetch(url, {
    method: 'PATCH',
    headers: {
      Authorization: 'Bearer owner',
      'Content-Type': 'application/json',
    },
    body: JSON.stringify({ fields }),
  });
  if (!response.ok) {
    const body = await readJson(response);
    throw new Error(`Could not write ${path}: ` +
        `${body?.error?.message || response.status}`);
  }
}

async function waitForEmulators() {
  const targets = [
    `http://${AUTH_HOST}/`,
    `http://${FIRESTORE_HOST}/`,
  ];
  for (const target of targets) {
    let ready = false;
    for (let attempt = 0; attempt < 30 && !ready; attempt++) {
      try {
        await fetch(target, { method: 'GET' });
        ready = true;
      } catch {
        await new Promise(resolve => setTimeout(resolve, 500));
      }
    }
    if (!ready) {
      throw new Error(`Emulator not reachable at ${target}. ` +
          'Start it with firebase.cmd emulators:start first.');
    }
  }
}

const now = new Date();

function daysAgo(days) {
  const date = new Date(now);
  date.setDate(date.getDate() - days);
  date.setHours(13, 0, 0, 0);
  return date;
}

function monthDay(monthOffset, day) {
  return new Date(now.getFullYear(), now.getMonth() + monthOffset, day,
      13, 0, 0, 0);
}

function expenseFields(userId, title, amount, category, spentOn, options = {}) {
  const fields = {
    userId: string(userId),
    title: string(title),
    amount: integer(amount),
    category: string(category),
    note: string(options.note || ''),
    spentOn: timestamp(spentOn),
    createdAt: timestamp(options.createdAt || spentOn),
  };
  if (options.source) {
    fields.source = string(options.source);
    fields.sourceId = string(options.sourceId || 'demo-ledger');
  }
  if (options.excluded) {
    fields.excluded = bool(true);
  }
  return fields;
}

async function main() {
  await waitForEmulators();

  const uids = {};
  for (const person of people) {
    uids[person.email] = await authUser(person);
    await patchDocument(`users/${uids[person.email]}`, {
      name: string(person.name),
      email: string(person.email),
      role: string('student'),
      credits: integer(person.credits),
    });
  }

  const arun = uids['arun@campuspay.test'];
  const riya = uids['riya@campuspay.test'];

  await patchDocument(`budgets/${arun}`, {
    monthlyBudget: integer(1000),
    categoryBudgets: map({
      food: 300,
      transport: 150,
      books: 200,
      shopping: 200,
      events: 50,
      health: 50,
      subscriptions: 25,
      other: 25,
    }),
    updatedAt: timestamp(now),
  });

  const expenses = [
    ['demo_lunch', expenseFields(arun, 'Canteen lunch', 120, 'food',
        daysAgo(2), { note: 'Rice bowl and juice' })],
    ['demo_bus', expenseFields(arun, 'Bus pass', 80, 'transport',
        daysAgo(4), { note: 'Weekly campus shuttle' })],
    ['demo_notes', expenseFields(arun, 'Semester notes', 150, 'books',
        daysAgo(6), { note: 'Print shop near the library' })],
    ['demo_hoodie', expenseFields(arun, 'Campus hoodie', 180, 'shopping',
        daysAgo(8), {
          note: 'Redeemed from the marketplace',
          source: 'marketplace',
          sourceId: 'demo-ledger-market',
        })],
    ['demo_transfer', expenseFields(arun, 'Sent to Riya', 100, 'other',
        daysAgo(10), {
          note: 'Split for dinner. Not really spending.',
          source: 'transfer',
          sourceId: 'demo-ledger-transfer',
          excluded: true,
        })],
    ['demo_last_month_food', expenseFields(arun, 'Canteen lunches', 450,
        'food', monthDay(-1, 10))],
    ['demo_last_month_shop', expenseFields(arun, 'Winter jacket', 300,
        'shopping', monthDay(-1, 18))],
    ['demo_two_months_food', expenseFields(arun, 'Canteen lunches', 350,
        'food', monthDay(-2, 12))],
  ];
  for (const [id, fields] of expenses) {
    await patchDocument(`expenses/${id}`, fields);
  }

  const items = [
    ['demo_hoodie_item', {
      title: string('Campus hoodie'),
      description: string('Navy hoodie with the CampusPay mark. ' +
          'Pick up at the student store.'),
      price: integer(150),
      stock: integer(20),
      active: bool(true),
      createdBy: string('demo-vendor'),
      createdAt: timestamp(daysAgo(20)),
    }],
    ['demo_coffee_item', {
      title: string('Coffee voucher'),
      description: string('One hot drink at the campus cafe.'),
      price: integer(50),
      stock: integer(30),
      active: bool(true),
      createdBy: string('demo-vendor'),
      createdAt: timestamp(daysAgo(18)),
    }],
  ];
  for (const [id, fields] of items) {
    await patchDocument(`market_items/${id}`, fields);
  }

  await patchDocument('events/demo_welcome_event', {
    title: string('Campus welcome meetup'),
    description: string('Meet other students and collect your welcome kit.'),
    credits: integer(50),
    date: string(new Date(now.getTime() + 7 * 86400000)
        .toISOString().slice(0, 10)),
    deadline: timestamp(new Date(now.getTime() + 6 * 86400000)),
    capacity: integer(100),
    registeredCount: integer(0),
    department: string('All Departments'),
    audienceTag: string('open_for_all'),
    eligibilityNote: string('Open to every student'),
    createdBy: string('demo-staff'),
    createdAt: timestamp(daysAgo(3)),
  });

  console.log('Local demo data seeded. Nothing left this computer.');
  console.log('');
  console.log(`Arun  ${'arun@campuspay.test'}  ${PASSWORD}  (uid ${arun})`);
  console.log(`Riya  ${'riya@campuspay.test'}  ${PASSWORD}  (uid ${riya})`);
  console.log('');
  console.log('Arun has 800 credits, 8 expenses across 3 months, a 1,000');
  console.log('credit monthly budget, and a hidden transfer to Riya.');
  console.log('Marketplace rewards and an upcoming event are ready too.');
}

main().catch(error => {
  console.error(error.message);
  process.exitCode = 1;
});
