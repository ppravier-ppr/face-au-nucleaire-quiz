import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import test from 'node:test';
import { fileURLToPath } from 'node:url';

import {
  buildQuiz,
  computePoolStats,
  gradeQuiz,
  indexFactSheetsById
} from '../js/quiz-engine.js';
import { createProgressStore } from '../js/storage.js';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const repoRoot = path.resolve(__dirname, '../..');

function seededRng(seed) {
  let s = seed >>> 0;
  return () => {
    s = (1664525 * s + 1013904223) >>> 0;
    return s / 0x100000000;
  };
}

function makeFixtures(sheetCount = 15) {
  const factSheets = [];
  const questions = [];
  for (let id = 1; id <= sheetCount; id += 1) {
    factSheets.push({
      id,
      slug: `slug-${id}`,
      title: `Affirmation ${id}`,
      verdict: 'Faux',
      categories: ['Climat'],
      summaryShort: `Résumé ${id}`,
      detailText: `Détail ${id}`,
      sources: [`Source ${id}`],
      url: `https://faceaunucleaire.fr/idee-recue/slug-${id}/`,
      modifiedAt: '2026-12-01T00:00:00'
    });
    for (const qNum of [1, 2]) {
      questions.push({
        id: `q${id}_${qNum}`,
        factSheetId: id,
        question: `Question ${id}.${qNum}`,
        choices: ['Choix A', 'Choix B', 'Choix C', 'Choix D'],
        correctIndex: 2,
        explanation: `Explication ${id}.${qNum}`,
        reviewStatus: 'draft_ai'
      });
    }
  }
  return { factSheets, factSheetsById: indexFactSheetsById(factSheets), questions };
}

function makeMockStorage() {
  const store = new Map();
  return {
    getItem: (k) => (store.has(k) ? store.get(k) : null),
    setItem: (k, v) => store.set(k, String(v)),
    removeItem: (k) => store.delete(k)
  };
}

test('NEW_ONLY selects unseen questions with max 1 question per fact sheet', () => {
  const { factSheetsById, questions } = makeFixtures(15);
  const history = {
    q1_1: { timesSeen: 1, timesCorrect: 1, timesWrong: 0, lastWasCorrect: true, lastSeenAt: 100 },
    q2_1: { timesSeen: 1, timesCorrect: 0, timesWrong: 1, lastWasCorrect: false, lastSeenAt: 200 }
  };

  const quiz = buildQuiz({
    mode: 'NEW_ONLY',
    questions,
    factSheetsById,
    historyByQuestionId: history,
    quizSize: 10,
    rng: seededRng(42)
  });

  assert.equal(quiz.questions.length, 10);
  assert.equal(quiz.poolNotice.type, 'none');
  assert.ok(quiz.questions.every((q) => !(q.questionId in history)));
  assert.equal(new Set(quiz.questions.map((q) => q.factSheetId)).size, 10);
});

test('OLD_ONLY strictly prioritizes currently wrong -> past wrong -> mastered (oldest first)', () => {
  const { factSheetsById, questions } = makeFixtures(15);
  const history = {
    // Tier 3 (never wrong)
    q1_1: { timesSeen: 2, timesCorrect: 2, timesWrong: 0, lastWasCorrect: true, lastSeenAt: 500 },
    q2_1: { timesSeen: 1, timesCorrect: 1, timesWrong: 0, lastWasCorrect: true, lastSeenAt: 400 },
    q3_1: { timesSeen: 1, timesCorrect: 1, timesWrong: 0, lastWasCorrect: true, lastSeenAt: 300 },
    q4_1: { timesSeen: 1, timesCorrect: 1, timesWrong: 0, lastWasCorrect: true, lastSeenAt: 200 },
    q5_1: { timesSeen: 1, timesCorrect: 1, timesWrong: 0, lastWasCorrect: true, lastSeenAt: 100 },
    q6_1: { timesSeen: 1, timesCorrect: 1, timesWrong: 0, lastWasCorrect: true, lastSeenAt: 50 },
    // Tier 2 (recovered after past error)
    q7_1: { timesSeen: 2, timesCorrect: 1, timesWrong: 1, lastWasCorrect: true, lastSeenAt: 600 },
    q8_1: { timesSeen: 3, timesCorrect: 1, timesWrong: 2, lastWasCorrect: true, lastSeenAt: 700 },
    q9_1: { timesSeen: 2, timesCorrect: 1, timesWrong: 1, lastWasCorrect: true, lastSeenAt: 800 },
    // Tier 1 (currently wrong)
    q10_1: { timesSeen: 1, timesCorrect: 0, timesWrong: 1, lastWasCorrect: false, lastSeenAt: 900 },
    q11_1: { timesSeen: 3, timesCorrect: 0, timesWrong: 3, lastWasCorrect: false, lastSeenAt: 950 },
    q12_1: { timesSeen: 2, timesCorrect: 0, timesWrong: 2, lastWasCorrect: false, lastSeenAt: 960 },
    q13_1: { timesSeen: 1, timesCorrect: 0, timesWrong: 1, lastWasCorrect: false, lastSeenAt: 970 }
  };

  const quiz = buildQuiz({
    mode: 'OLD_ONLY',
    questions,
    factSheetsById,
    historyByQuestionId: history,
    quizSize: 10,
    rng: seededRng(7)
  });

  assert.equal(quiz.questions.length, 10);
  const pickedIds = quiz.questions.map((q) => q.questionId);
  assert.equal(pickedIds[0], 'q11_1');
  assert.equal(pickedIds[1], 'q12_1');
  assert.deepEqual(new Set(pickedIds.slice(0, 4)), new Set(['q10_1', 'q11_1', 'q12_1', 'q13_1']));
  assert.ok(quiz.questions.slice(0, 4).every((q) => q.wasPreviouslyWrong));

  assert.equal(pickedIds[4], 'q8_1');
  assert.deepEqual(new Set(pickedIds.slice(4, 7)), new Set(['q7_1', 'q8_1', 'q9_1']));
  assert.equal(quiz.questions[4].wasPreviouslyWrong, false);

  assert.deepEqual(new Set(pickedIds.slice(7, 10)), new Set(['q6_1', 'q5_1', 'q4_1']));
});

test('MIXED surfaces up to 3 currently wrong questions first', () => {
  const { factSheetsById, questions } = makeFixtures(15);
  const history = {
    q1_1: { timesSeen: 1, timesCorrect: 0, timesWrong: 1, lastWasCorrect: false, lastSeenAt: 100 },
    q2_1: { timesSeen: 2, timesCorrect: 0, timesWrong: 2, lastWasCorrect: false, lastSeenAt: 200 },
    q3_1: { timesSeen: 3, timesCorrect: 0, timesWrong: 3, lastWasCorrect: false, lastSeenAt: 300 },
    q4_1: { timesSeen: 4, timesCorrect: 0, timesWrong: 4, lastWasCorrect: false, lastSeenAt: 400 }
  };

  const quiz = buildQuiz({
    mode: 'MIXED',
    questions,
    factSheetsById,
    historyByQuestionId: history,
    quizSize: 10,
    rng: seededRng(21)
  });

  assert.equal(quiz.questions.length, 10);
  const prefixIds = quiz.questions.slice(0, 3).map((q) => q.questionId);
  assert.deepEqual(prefixIds, ['q4_1', 'q3_1', 'q2_1']);
});

test('empty pool notices and fewer-than-requested backfill work properly', () => {
  const { factSheetsById, questions } = makeFixtures(3); // 3 sheets x 2 = 6 total

  const noHistory = buildQuiz({ mode: 'OLD_ONLY', questions, factSheetsById, historyByQuestionId: {}, quizSize: 10 });
  assert.equal(noHistory.questions.length, 0);
  assert.equal(noHistory.poolNotice.type, 'no_history_yet');

  const allSeen = Object.fromEntries(
    questions.map((q) => [q.id, { timesSeen: 1, timesCorrect: 1, timesWrong: 0, lastWasCorrect: true, lastSeenAt: 10 }])
  );
  const noNew = buildQuiz({ mode: 'NEW_ONLY', questions, factSheetsById, historyByQuestionId: allSeen, quizSize: 10 });
  assert.equal(noNew.questions.length, 0);
  assert.equal(noNew.poolNotice.type, 'no_new_questions_left');

  const shortQuiz = buildQuiz({ mode: 'MIXED', questions, factSheetsById, historyByQuestionId: {}, quizSize: 10, rng: seededRng(5) });
  assert.equal(shortQuiz.questions.length, 6);
  assert.deepEqual(shortQuiz.poolNotice, {
    type: 'fewer_than_requested',
    availableCount: 6,
    requestedCount: 10
  });
});

test('shuffled choices preserve exact correct answer text', () => {
  const { factSheetsById, questions } = makeFixtures(12);
  const quiz = buildQuiz({ mode: 'NEW_ONLY', questions, factSheetsById, quizSize: 10, rng: seededRng(99) });
  for (const q of quiz.questions) {
    assert.equal(q.displayChoices.length, 4);
    assert.equal(q.displayChoices[q.correctDisplayIndex], 'Choix C');
  }
});

test('gradeQuiz computes all French mention buckets identically to Android', () => {
  assert.equal(gradeQuiz(10, 10).labelFr, 'Expert du nucléaire !');
  assert.equal(gradeQuiz(8, 10).labelFr, 'Très solide !');
  assert.equal(gradeQuiz(6, 10).labelFr, 'Bon niveau');
  assert.equal(gradeQuiz(4, 10).labelFr, 'En progrès');
  assert.equal(gradeQuiz(3, 10).labelFr, 'À approfondir');
  assert.equal(gradeQuiz(0, 0).percentage, 0);
});

test('progress store records sessions, computes stats, exports/imports JSON, and resets safely', () => {
  const { factSheets, factSheetsById, questions } = makeFixtures(10);
  const store = createProgressStore(makeMockStorage());
  store.setPoolMode('MIXED');

  const quiz = buildQuiz({ mode: 'NEW_ONLY', questions, factSheetsById, quizSize: 2, rng: seededRng(3) });
  const answers = [
    { question: quiz.questions[0], selectedDisplayIndex: quiz.questions[0].correctDisplayIndex },
    { question: quiz.questions[1], selectedDisplayIndex: (quiz.questions[1].correctDisplayIndex + 1) % 4 }
  ];
  const grade = gradeQuiz(1, 2);

  store.recordCompletedSession({ mode: 'NEW_ONLY', answers, grade, completedAt: 1700000000000 });
  const state = store.getState();
  assert.equal(state.sessions.length, 1);
  assert.equal(state.sessions[0].score, 1);

  const stats = computePoolStats(factSheets, questions, state.history);
  assert.equal(stats.seenQuestions, 2);
  assert.equal(stats.unseenQuestions, 18);
  assert.equal(stats.currentlyWrongQuestions, 1);

  const backup = store.exportJson();
  store.resetProgress();
  assert.equal(store.getState().sessions.length, 0);
  assert.equal(store.getState().poolMode, 'MIXED');

  const restored = store.importJson(backup);
  assert.equal(restored.sessions.length, 1);
  assert.equal(Object.keys(restored.history).length, 2);

  assert.throws(() => store.importJson('{not json'), /JSON valide/);
});

test('web catalog JSON is byte-identical to Android bundled catalog JSON and valid', () => {
  const androidPath = path.join(repoRoot, 'app/src/main/assets/quiz_catalog.json');
  const webPath = path.join(repoRoot, 'web/data/quiz_catalog.json');

  const androidBuf = fs.readFileSync(androidPath);
  const webBuf = fs.readFileSync(webPath);
  assert.ok(androidBuf.equals(webBuf), 'web/data/quiz_catalog.json must match Android assets/quiz_catalog.json');

  const catalog = JSON.parse(webBuf.toString('utf8'));
  assert.equal(catalog.schemaVersion, 1);
  assert.equal(catalog.factSheets.length, 103);
  assert.equal(catalog.questions.length, 206);
});
