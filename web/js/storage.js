/**
 * Local browser persistence layer with safe in-memory fallback and JSON backup import/export.
 */

import { normalizePoolMode } from './quiz-engine.js';

export const STORAGE_KEY = 'fan_quiz_state_v1';

function createMemoryStorage() {
  const map = new Map();
  return {
    getItem: (key) => (map.has(key) ? map.get(key) : null),
    setItem: (key, value) => map.set(key, String(value)),
    removeItem: (key) => map.delete(key)
  };
}

function defaultState() {
  return {
    version: 1,
    poolMode: 'NEW_ONLY',
    history: {},
    sessions: [],
    lastReloadAt: 0
  };
}

function sanitizeHistoryEntry(raw) {
  if (!raw || typeof raw !== 'object') return null;
  const timesSeen = Number.isFinite(raw.timesSeen) ? Math.max(0, Math.floor(raw.timesSeen)) : 0;
  const timesCorrect = Number.isFinite(raw.timesCorrect) ? Math.max(0, Math.floor(raw.timesCorrect)) : 0;
  const timesWrong = Number.isFinite(raw.timesWrong) ? Math.max(0, Math.floor(raw.timesWrong)) : 0;
  const lastSeenAt = Number.isFinite(raw.lastSeenAt) ? Math.max(0, Math.floor(raw.lastSeenAt)) : 0;
  return {
    timesSeen,
    timesCorrect,
    timesWrong,
    lastWasCorrect: Boolean(raw.lastWasCorrect),
    lastSeenAt
  };
}

function sanitizeAnswer(raw) {
  if (!raw || typeof raw !== 'object') return null;
  return {
    questionId: String(raw.questionId ?? ''),
    questionText: String(raw.questionText ?? ''),
    selectedAnswerText: String(raw.selectedAnswerText ?? ''),
    correctAnswerText: String(raw.correctAnswerText ?? ''),
    isCorrect: Boolean(raw.isCorrect),
    factSheetUrl: String(raw.factSheetUrl ?? ''),
    factSheetTitle: String(raw.factSheetTitle ?? ''),
    factSheetVerdict: String(raw.factSheetVerdict ?? ''),
    explanation: String(raw.explanation ?? '')
  };
}

function sanitizeSession(raw) {
  if (!raw || typeof raw !== 'object') return null;
  const answers = Array.isArray(raw.answers) ? raw.answers.map(sanitizeAnswer).filter(Boolean) : [];
  const totalQuestions = Number.isFinite(raw.totalQuestions)
    ? Math.max(0, Math.floor(raw.totalQuestions))
    : answers.length;
  const score = Number.isFinite(raw.score)
    ? Math.max(0, Math.min(totalQuestions, Math.floor(raw.score)))
    : answers.filter((a) => a.isCorrect).length;
  return {
    sessionId: String(raw.sessionId ?? `s-${Date.now()}-${Math.random().toString(36).slice(2, 8)}`),
    completedAt: Number.isFinite(raw.completedAt) ? Math.max(0, Math.floor(raw.completedAt)) : Date.now(),
    poolMode: normalizePoolMode(raw.poolMode),
    score,
    totalQuestions,
    gradeLabel: String(raw.gradeLabel ?? ''),
    answers
  };
}

function sanitizeState(raw) {
  if (!raw || typeof raw !== 'object') {
    throw new Error('Format de sauvegarde invalide.');
  }
  const history = {};
  if (raw.history && typeof raw.history === 'object' && !Array.isArray(raw.history)) {
    for (const [key, value] of Object.entries(raw.history)) {
      if (typeof key !== 'string' || !key) continue;
      const entry = sanitizeHistoryEntry(value);
      if (entry) history[key] = entry;
    }
  }
  const sessions = Array.isArray(raw.sessions)
    ? raw.sessions.map(sanitizeSession).filter(Boolean)
    : [];
  const lastReloadAt = Number.isFinite(raw.lastReloadAt) ? Math.max(0, Math.floor(raw.lastReloadAt)) : 0;

  return {
    version: 1,
    poolMode: normalizePoolMode(raw.poolMode),
    history,
    sessions,
    lastReloadAt
  };
}

export function createProgressStore(storageBackend) {
  let backend = storageBackend;
  let usingFallbackMemory = false;

  if (!backend) {
    try {
      backend = globalThis.localStorage;
      const probeKey = `${STORAGE_KEY}_probe`;
      backend.setItem(probeKey, '1');
      backend.removeItem(probeKey);
    } catch {
      backend = createMemoryStorage();
      usingFallbackMemory = true;
    }
  }

  function readState() {
    try {
      const raw = backend.getItem(STORAGE_KEY);
      if (!raw) return defaultState();
      return sanitizeState(JSON.parse(raw));
    } catch {
      return defaultState();
    }
  }

  function writeState(state) {
    try {
      backend.setItem(STORAGE_KEY, JSON.stringify(state));
    } catch {
      backend = createMemoryStorage();
      usingFallbackMemory = true;
      backend.setItem(STORAGE_KEY, JSON.stringify(state));
    }
    return state;
  }

  return {
    isUsingMemoryFallback() {
      return usingFallbackMemory;
    },

    getState() {
      return readState();
    },

    setPoolMode(mode) {
      const state = readState();
      state.poolMode = normalizePoolMode(mode);
      return writeState(state);
    },

    setLastReloadAt(timestamp) {
      const state = readState();
      state.lastReloadAt = Number.isFinite(timestamp) ? Math.floor(timestamp) : Date.now();
      return writeState(state);
    },

    recordCompletedSession({ mode, answers, grade, completedAt = Date.now() }) {
      const state = readState();
      const nextHistory = { ...state.history };

      const storedAnswers = answers.map((item) => {
        const q = item.question;
        const isCorrect = item.selectedDisplayIndex === q.correctDisplayIndex;
        const prev = nextHistory[q.questionId];

        nextHistory[q.questionId] = {
          timesSeen: (prev?.timesSeen ?? 0) + 1,
          timesCorrect: (prev?.timesCorrect ?? 0) + (isCorrect ? 1 : 0),
          timesWrong: (prev?.timesWrong ?? 0) + (isCorrect ? 0 : 1),
          lastWasCorrect: isCorrect,
          lastSeenAt: completedAt
        };

        return {
          questionId: q.questionId,
          questionText: q.prompt,
          selectedAnswerText: q.displayChoices[item.selectedDisplayIndex] ?? '',
          correctAnswerText: q.displayChoices[q.correctDisplayIndex] ?? '',
          isCorrect,
          factSheetUrl: q.factSheetUrl,
          factSheetTitle: q.factSheetTitle,
          factSheetVerdict: q.factSheetVerdict,
          explanation: q.explanation
        };
      });

      const session = {
        sessionId: `s-${completedAt}-${Math.random().toString(36).slice(2, 8)}`,
        completedAt,
        poolMode: normalizePoolMode(mode),
        score: grade.correctCount,
        totalQuestions: grade.totalCount,
        gradeLabel: grade.labelFr,
        answers: storedAnswers
      };

      state.history = nextHistory;
      state.sessions = [session, ...state.sessions];
      writeState(state);
      return session;
    },

    resetProgress() {
      const state = readState();
      state.history = {};
      state.sessions = [];
      return writeState(state);
    },

    exportJson() {
      const state = readState();
      return JSON.stringify(
        {
          app: 'face-au-nucleaire-quiz',
          exportedAt: new Date().toISOString(),
          ...state
        },
        null,
        2
      );
    },

    importJson(rawJson) {
      let parsed;
      try {
        parsed = JSON.parse(rawJson);
      } catch {
        throw new Error('Le fichier sélectionné n’est pas un JSON valide.');
      }
      if (!parsed || typeof parsed !== 'object' || Array.isArray(parsed)) {
        throw new Error('Structure de sauvegarde invalide.');
      }
      if (!('history' in parsed) && !('sessions' in parsed)) {
        throw new Error('Ce fichier ne contient pas de données de progression compatibles.');
      }
      const clean = sanitizeState(parsed);
      return writeState(clean);
    }
  };
}
