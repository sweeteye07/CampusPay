import { readFileSync } from 'node:fs';
import { initializeTestEnvironment, assertSucceeds, assertFails } from '@firebase/rules-unit-testing';
import { doc, updateDoc, setDoc, addDoc, collection, getDoc, deleteDoc,
         serverTimestamp } from 'firebase/firestore';

const RULES = readFileSync(new URL('./firestore.rules', import.meta.url), 'utf8');

const ADMIN_UID = 'adminUid';
const STAFF_UID = 'staffUid';
const STUDENT_UID = 'studentUid';
const LEGACY_EVENT = 'legacyEvent';
const MODERN_EVENT = 'modernEvent';
const LEGACY_ITEM = 'legacyItem';
const EXPENSE_OWNER = STUDENT_UID;
const MODERN_ITEM = 'modernItem';
const BUYER_ITEM = 'buyerItem';

const env = await initializeTestEnvironment({
  projectId: 'demo-campuspay',
  firestore: { rules: RULES },
});

// Seed accounts + a legacy event (no createdBy/createdAt) and a normal one.
await env.withSecurityRulesDisabled(async (ctx) => {
  const db = ctx.firestore();
  await setDoc(doc(db, 'users', ADMIN_UID), { name: 'Admin', email: 'a@x.com', role: 'admin', credits: 100 });
  await setDoc(doc(db, 'users', STAFF_UID), { name: 'Staff', email: 'st@x.com', role: 'organizer', credits: 0 });
  await setDoc(doc(db, 'users', STUDENT_UID), { name: 'Stud', email: 's@x.com', role: 'student', credits: 10 });
  await setDoc(doc(db, 'events', LEGACY_EVENT), {
    title: 'Legacy', description: 'old', credits: 100, date: '2026-10-05', registeredCount: 0,
  });
  await setDoc(doc(db, 'events', MODERN_EVENT), {
    title: 'Modern', description: 'new', credits: 50, date: '2026-11-26',
    createdBy: ADMIN_UID, createdAt: new Date(), deadline: new Date(Date.now() + 864e5),
    capacity: 50, registeredCount: 0, department: 'All Departments',
    audienceTag: 'open_for_all', eligibilityNote: 'Open to everyone',
  });
  // Legacy listing predates createdBy/createdAt; modern ones carry them.
  await setDoc(doc(db, 'market_items', LEGACY_ITEM), {
    title: 'Legacy tee', description: 'old', price: 50, stock: 10, active: true,
  });
  await setDoc(doc(db, 'market_items', MODERN_ITEM), {
    title: 'Modern tee', description: 'new', price: 80, stock: 5, active: true,
    createdBy: STAFF_UID, createdAt: new Date(),
  });
  await setDoc(doc(db, 'market_items', BUYER_ITEM), {
    title: 'Buy tee', description: 'new', price: 100, stock: 3, active: true,
    createdBy: STAFF_UID, createdAt: new Date(),
  });
  await setDoc(doc(db, 'expenses', 'ownExpense'), {
    userId: EXPENSE_OWNER, title: 'Lunch', amount: 40, category: 'food',
    note: '', spentOn: new Date(), createdAt: new Date(),
  });
  await setDoc(doc(db, 'budgets', EXPENSE_OWNER), {
    monthlyBudget: 500, categoryBudgets: { food: 200 }, updatedAt: new Date(),
  });
});

// Mirrors CreateItemActivity.updateItem(): the client sends only these
// fields, so a legacy doc keeps its missing createdBy/createdAt.
const itemUpdate = {
  title: 'Legacy tee edited', description: 'old', price: 60, stock: 9, active: true,
};

const listingUpdate = {
  title: 'Legacy edited', description: 'old', credits: 100, date: '2026-10-05',
  deadline: new Date(Date.now() + 864e5), capacity: 50,
  department: 'All Departments', audienceTag: 'open_for_all',
  eligibilityNote: 'Open to everyone',
};

const adminDb = env.authenticatedContext(ADMIN_UID, { email: 'a@x.com' }).firestore();
const staffDb = env.authenticatedContext(STAFF_UID, { email: 'st@x.com' }).firestore();
const studentDb = env.authenticatedContext(STUDENT_UID, { email: 's@x.com' }).firestore();

const results = [];
async function check(name, fn, expectSucceed) {
  try {
    await fn();
    results.push([name, expectSucceed ? 'PASS' : 'FAIL (was allowed, expected deny)']);
  } catch (e) {
    results.push([name, expectSucceed ? `FAIL (${e.code || e.message})` : 'PASS']);
  }
}

// The bug: legacy event edit used to fail with PERMISSION_DENIED.
await check('admin edits legacy event (no createdBy/createdAt)',
  () => updateDoc(doc(adminDb, 'events', LEGACY_EVENT), listingUpdate), true);

// Regression guards.
await check('admin edits normal event',
  () => updateDoc(doc(adminDb, 'events', MODERN_EVENT), { ...listingUpdate, title: 'Modern edited' }), true);

await check('student cannot edit any event',
  () => updateDoc(doc(studentDb, 'events', MODERN_EVENT), { title: 'hacked' }), false);

await check('admin cannot change registeredCount via listing edit',
  () => updateDoc(doc(adminDb, 'events', MODERN_EVENT), { registeredCount: 99 }), false);

await check('admin cannot smuggle an unknown field',
  () => updateDoc(doc(adminDb, 'events', LEGACY_EVENT), { ...listingUpdate, hackField: 1 }), false);

// Marketplace: same legacy-doc bug — editing an old listing used to fail
// because createdBy/createdAt were compared against absent fields.
await check('staff edits legacy market item (no createdBy/createdAt)',
  () => updateDoc(doc(staffDb, 'market_items', LEGACY_ITEM), itemUpdate), true);

await check('staff edits own market item',
  () => updateDoc(doc(staffDb, 'market_items', MODERN_ITEM), { ...itemUpdate, title: 'Modern tee edited' }), true);

await check('student cannot edit a market item',
  () => updateDoc(doc(studentDb, 'market_items', MODERN_ITEM), { price: 1 }), false);

await check('staff cannot rewrite createdBy on a market item',
  () => updateDoc(doc(staffDb, 'market_items', MODERN_ITEM), { ...itemUpdate, createdBy: ADMIN_UID }), false);

await check('student can still spend one unit of stock',
  () => updateDoc(doc(studentDb, 'market_items', BUYER_ITEM), { stock: 2 }), true);

// Spending tracker: expenses are private to their owner, budgets too.
await check('owner logs an expense',
  () => addDoc(collection(studentDb, 'expenses'), {
    userId: EXPENSE_OWNER, title: 'Bus pass', amount: 60,
    category: 'transport', note: 'weekly', spentOn: new Date(),
    createdAt: serverTimestamp(),
  }), true);

await check('expense cannot be tagged with another user id',
  () => addDoc(collection(studentDb, 'expenses'), {
    userId: ADMIN_UID, title: 'Fake', amount: 10, category: 'other',
    note: '', spentOn: new Date(), createdAt: serverTimestamp(),
  }), false);

await check('zero-amount expense is rejected',
  () => addDoc(collection(studentDb, 'expenses'), {
    userId: EXPENSE_OWNER, title: 'Nothing', amount: 0,
    category: 'other', note: '', spentOn: new Date(),
    createdAt: serverTimestamp(),
  }), false);

await check('unknown expense category is rejected',
  () => addDoc(collection(studentDb, 'expenses'), {
    userId: EXPENSE_OWNER, title: 'Crypto', amount: 10,
    category: 'crypto', note: '', spentOn: new Date(),
    createdAt: serverTimestamp(),
  }), false);

// Auto-captured spending: the wallet records marketplace redemptions and
// outgoing transfers with a source tag. The document id is derived from the
// ledger entry, so capturing the same entry twice cannot create a second row.
await check('owner auto-captures a marketplace spend',
  () => setDoc(doc(studentDb, 'expenses', 'auto_ledger1'), {
    userId: EXPENSE_OWNER, title: 'Campus hoodie', amount: 250,
    category: 'shopping', note: '', spentOn: new Date(),
    createdAt: serverTimestamp(), source: 'marketplace', sourceId: 'ledger1',
  }), true);

await check('owner auto-captures an outgoing transfer',
  () => setDoc(doc(studentDb, 'expenses', 'auto_ledger2'), {
    userId: EXPENSE_OWNER, title: 'Sent to Riya', amount: 75,
    category: 'other', note: '', spentOn: new Date(),
    createdAt: serverTimestamp(), source: 'transfer', sourceId: 'ledger2',
  }), true);

await check('unknown expense source is rejected',
  () => setDoc(doc(studentDb, 'expenses', 'auto_ledger3'), {
    userId: EXPENSE_OWNER, title: 'Mystery', amount: 10,
    category: 'other', note: '', spentOn: new Date(),
    createdAt: serverTimestamp(), source: 'stolen', sourceId: 'ledger3',
  }), false);

await check('owner edits an auto-captured expense',
  () => updateDoc(doc(studentDb, 'expenses', 'auto_ledger1'), {
    userId: EXPENSE_OWNER, title: 'Hoodie', amount: 240, category: 'shopping',
    note: 'sale price', spentOn: new Date(),
    source: 'marketplace', sourceId: 'ledger1',
  }), true);

await check('owner marks an auto-captured transfer as not counted',
  () => updateDoc(doc(studentDb, 'expenses', 'auto_ledger2'), {
    excluded: true,
  }), true);

await check('manual expense cannot be marked as not counted',
  () => addDoc(collection(studentDb, 'expenses'), {
    userId: EXPENSE_OWNER, title: 'Manual', amount: 10,
    category: 'other', note: '', spentOn: new Date(),
    createdAt: serverTimestamp(), excluded: true,
  }), false);

await check('another user cannot read an expense',
  () => getDoc(doc(adminDb, 'expenses', 'ownExpense')), false);

await check('owner saves a budget',
  () => setDoc(doc(studentDb, 'budgets', EXPENSE_OWNER), {
    monthlyBudget: 600, categoryBudgets: { food: 250 },
    updatedAt: serverTimestamp(),
  }), true);

await check('another user cannot overwrite a budget',
  () => setDoc(doc(adminDb, 'budgets', EXPENSE_OWNER), {
    monthlyBudget: 1, categoryBudgets: {}, updatedAt: serverTimestamp(),
  }), false);

// Budget validation mirrors the app's limits.
await check('owner clears the budget back to zero',
  () => setDoc(doc(studentDb, 'budgets', EXPENSE_OWNER), {
    monthlyBudget: 0, categoryBudgets: {}, updatedAt: serverTimestamp(),
  }), true);

await check('budget with an unknown category is rejected',
  () => setDoc(doc(studentDb, 'budgets', EXPENSE_OWNER), {
    monthlyBudget: 600, categoryBudgets: { crypto: 50 },
    updatedAt: serverTimestamp(),
  }), false);

await check('budget with a negative category cap is rejected',
  () => setDoc(doc(studentDb, 'budgets', EXPENSE_OWNER), {
    monthlyBudget: 600, categoryBudgets: { food: -5 },
    updatedAt: serverTimestamp(),
  }), false);

await check('budget with a zero category cap is rejected',
  () => setDoc(doc(studentDb, 'budgets', EXPENSE_OWNER), {
    monthlyBudget: 600, categoryBudgets: { food: 0 },
    updatedAt: serverTimestamp(),
  }), false);

await check('monthly budget above one million is rejected',
  () => setDoc(doc(studentDb, 'budgets', EXPENSE_OWNER), {
    monthlyBudget: 1000001, categoryBudgets: {},
    updatedAt: serverTimestamp(),
  }), false);

await check('category cap above one million is rejected',
  () => setDoc(doc(studentDb, 'budgets', EXPENSE_OWNER), {
    monthlyBudget: 600, categoryBudgets: { food: 1000001 },
    updatedAt: serverTimestamp(),
  }), false);

await check('owner sets a category cap of exactly one million',
  () => setDoc(doc(studentDb, 'budgets', EXPENSE_OWNER), {
    monthlyBudget: 1000000, categoryBudgets: { subscriptions: 1000000 },
    updatedAt: serverTimestamp(),
  }), true);

await check('expense above one million is rejected',
  () => addDoc(collection(studentDb, 'expenses'), {
    userId: EXPENSE_OWNER, title: 'Too big', amount: 1000001,
    category: 'other', note: '', spentOn: new Date(),
    createdAt: serverTimestamp(),
  }), false);

await check('another user cannot delete an expense',
  () => deleteDoc(doc(adminDb, 'expenses', 'ownExpense')), false);

await check('owner deletes their own expense',
  () => deleteDoc(doc(studentDb, 'expenses', 'auto_ledger2')), true);

for (const [name, verdict] of results) console.log(`${verdict.padEnd(6)} ${name}`);

await env.cleanup();
process.exit(results.some(([, v]) => v.startsWith('FAIL')) ? 1 : 0);
