/**
 * Pure quiz selection, prioritization, grading, and statistics engine.
 * Mirrors the Android Kotlin domain layer (QuizBuilderUseCase & GradingUseCase) 1-to-1.
 */

export const DEFAULT_QUIZ_SIZE = 10;
export const MIXED_PRIORITY_MISSED_CAP = 3;

export const POOL_MODES = Object.freeze({
  NEW_ONLY: {
    id: 'NEW_ONLY',
    titleFr: 'Nouvelles questions uniquement',
    descriptionFr: 'Propose uniquement des questions auxquelles vous n’avez pas encore répondu.'
  },
  MIXED: {
    id: 'MIXED',
    titleFr: 'Nouvelles et déjà vues',
    descriptionFr: 'Combine nouvelles questions et révision prioritaire de vos erreurs passées.'
  },
  OLD_ONLY: {
    id: 'OLD_ONLY',
    titleFr: 'Questions déjà vues uniquement',
    descriptionFr: 'Mode entraînement : révise les questions déjà vues, en priorité celles ratées.'
  }
});

export const POOL_MODE_LIST = Object.freeze([
  POOL_MODES.NEW_ONLY,
  POOL_MODES.MIXED,
  POOL_MODES.OLD_ONLY
]);

export function normalizePoolMode(value) {
  return Object.hasOwn(POOL_MODES, value) ? value : 'NEW_ONLY';
}

function shuffled(items, rng = Math.random) {
  const arr = items.slice();
  for (let i = arr.length - 1; i > 0; i -= 1) {
    const j = Math.floor(rng() * (i + 1));
    const tmp = arr[i];
    arr[i] = arr[j];
    arr[j] = tmp;
  }
  return arr;
}

function selectWithFactSheetDiversity(orderedCandidates, limit) {
  if (limit <= 0 || orderedCandidates.length === 0) {
    return [];
  }

  const selected = [];
  const selectedIds = new Set();
  const usedSheetIds = new Set();

  // Pass 1: maximum 1 question per fact sheet
  for (const candidate of orderedCandidates) {
    if (selected.length >= limit) break;
    if (!usedSheetIds.has(candidate.factSheetId)) {
      selected.push(candidate);
      selectedIds.add(candidate.id);
      usedSheetIds.add(candidate.factSheetId);
    }
  }

  // Pass 2: if fewer than `limit` distinct fact sheets were eligible, allow a 2nd question
  if (selected.length < limit) {
    for (const candidate of orderedCandidates) {
      if (selected.length >= limit) break;
      if (!selectedIds.has(candidate.id)) {
        selected.push(candidate);
        selectedIds.add(candidate.id);
      }
    }
  }

  return selected;
}

function buildOldOnlyPriorityOrder(activeQuestions, historyByQuestionId, rng) {
  const seen = activeQuestions.filter((q) => (historyByQuestionId[q.id]?.timesSeen ?? 0) > 0);
  if (seen.length === 0) return [];

  // Tier 1: Most recently answered WRONG (highest priority), highest timesWrong first
  const tier1 = shuffled(
    seen.filter((q) => !historyByQuestionId[q.id].lastWasCorrect),
    rng
  ).sort((a, b) => historyByQuestionId[b.id].timesWrong - historyByQuestionId[a.id].timesWrong);

  // Tier 2: Recovered after at least one past error (medium priority)
  const tier2 = shuffled(
    seen.filter((q) => {
      const h = historyByQuestionId[q.id];
      return h.lastWasCorrect && h.timesWrong > 0;
    }),
    rng
  ).sort((a, b) => {
    const ha = historyByQuestionId[a.id];
    const hb = historyByQuestionId[b.id];
    if (hb.timesWrong !== ha.timesWrong) return hb.timesWrong - ha.timesWrong;
    return ha.lastSeenAt - hb.lastSeenAt;
  });

  // Tier 3: Never missed yet (lowest priority), oldest seen first
  const tier3 = shuffled(
    seen.filter((q) => {
      const h = historyByQuestionId[q.id];
      return h.lastWasCorrect && h.timesWrong === 0;
    }),
    rng
  ).sort((a, b) => historyByQuestionId[a.id].lastSeenAt - historyByQuestionId[b.id].lastSeenAt);

  return [...tier1, ...tier2, ...tier3];
}

function buildMixedOrder(activeQuestions, historyByQuestionId, rng) {
  const currentlyWrong = shuffled(
    activeQuestions.filter((q) => {
      const h = historyByQuestionId[q.id];
      return h && h.timesSeen > 0 && !h.lastWasCorrect;
    }),
    rng
  ).sort((a, b) => historyByQuestionId[b.id].timesWrong - historyByQuestionId[a.id].timesWrong);

  const prefixCap = Math.min(MIXED_PRIORITY_MISSED_CAP, currentlyWrong.length);
  const priorityPrefix = selectWithFactSheetDiversity(currentlyWrong, prefixCap);
  const prefixIds = new Set(priorityPrefix.map((q) => q.id));
  const rest = shuffled(
    activeQuestions.filter((q) => !prefixIds.has(q.id)),
    rng
  );
  return [...priorityPrefix, ...rest];
}

export function indexFactSheetsById(factSheets) {
  const map = new Map();
  for (const sheet of factSheets) {
    map.set(sheet.id, sheet);
  }
  return map;
}

export function buildQuiz({
  mode,
  questions,
  factSheetsById,
  historyByQuestionId = {},
  quizSize = DEFAULT_QUIZ_SIZE,
  rng = Math.random
}) {
  const resolvedMode = normalizePoolMode(mode);
  const sheetLookup = factSheetsById instanceof Map
    ? factSheetsById
    : indexFactSheetsById(Array.isArray(factSheetsById) ? factSheetsById : Object.values(factSheetsById));

  const activeQuestions = (questions ?? []).filter(
    (q) => q && q.isActive !== false && sheetLookup.has(q.factSheetId)
  );

  if (activeQuestions.length === 0) {
    return {
      mode: resolvedMode,
      questions: [],
      requestedCount: quizSize,
      poolNotice: { type: 'no_questions_in_catalog' }
    };
  }

  let orderedCandidates;
  if (resolvedMode === 'NEW_ONLY') {
    orderedCandidates = shuffled(
      activeQuestions.filter((q) => (historyByQuestionId[q.id]?.timesSeen ?? 0) === 0),
      rng
    );
  } else if (resolvedMode === 'OLD_ONLY') {
    orderedCandidates = buildOldOnlyPriorityOrder(activeQuestions, historyByQuestionId, rng);
  } else {
    orderedCandidates = buildMixedOrder(activeQuestions, historyByQuestionId, rng);
  }

  if (orderedCandidates.length === 0) {
    const noticeType = resolvedMode === 'NEW_ONLY'
      ? 'no_new_questions_left'
      : resolvedMode === 'OLD_ONLY'
        ? 'no_history_yet'
        : 'no_questions_in_catalog';
    return {
      mode: resolvedMode,
      questions: [],
      requestedCount: quizSize,
      poolNotice: { type: noticeType }
    };
  }

  const selected = selectWithFactSheetDiversity(orderedCandidates, quizSize);
  const preparedQuestions = selected.map((q) => {
    const sheet = sheetLookup.get(q.factSheetId);
    const history = historyByQuestionId[q.id];
    const indexedChoices = q.choices.map((text, index) => ({ index, text }));
    const shuffledChoices = shuffled(indexedChoices, rng);
    const newCorrectIndex = Math.max(
      0,
      shuffledChoices.findIndex((item) => item.index === q.correctIndex)
    );

    return {
      questionId: q.id,
      factSheetId: sheet.id,
      factSheetTitle: sheet.title,
      factSheetVerdict: sheet.verdict,
      factSheetCategory: (sheet.categories && sheet.categories[0]) || 'Nucléaire',
      factSheetSummaryShort: sheet.summaryShort || '',
      factSheetUrl: sheet.url,
      prompt: q.question,
      displayChoices: shuffledChoices.map((item) => item.text),
      correctDisplayIndex: newCorrectIndex,
      explanation: q.explanation,
      wasPreviouslyWrong: Boolean(history && history.timesSeen > 0 && !history.lastWasCorrect),
      timesSeenBefore: history?.timesSeen ?? 0
    };
  });

  const poolNotice = preparedQuestions.length < quizSize
    ? {
        type: 'fewer_than_requested',
        availableCount: preparedQuestions.length,
        requestedCount: quizSize
      }
    : { type: 'none' };

  return {
    mode: resolvedMode,
    questions: preparedQuestions,
    requestedCount: quizSize,
    poolNotice
  };
}

export function gradeQuiz(correctCount, totalCount) {
  if (!totalCount || totalCount <= 0) {
    return {
      correctCount: 0,
      totalCount: 0,
      percentage: 0,
      labelFr: 'À approfondir',
      encouragementFr: 'Lancez un quiz pour démarrer votre entraînement.'
    };
  }

  const clampedCorrect = Math.max(0, Math.min(correctCount, totalCount));
  const percentage = Math.round((clampedCorrect / totalCount) * 100);

  let labelFr;
  let encouragementFr;
  if (percentage === 100) {
    labelFr = 'Expert du nucléaire !';
    encouragementFr = 'Sans faute ! Vous maîtrisez parfaitement les fiches sourcées de Face au Nucléaire.';
  } else if (percentage >= 80) {
    labelFr = 'Très solide !';
    encouragementFr = 'Excellente maîtrise des faits et des ordres de grandeur pour porter la parole scientifique.';
  } else if (percentage >= 60) {
    labelFr = 'Bon niveau';
    encouragementFr = 'De solides bases. Consultez les fiches associées aux questions manquées pour vous perfectionner.';
  } else if (percentage >= 40) {
    labelFr = 'En progrès';
    encouragementFr = 'Plusieurs idées reçues restent piégeuses : le mode révision vous aidera à les consolider.';
  } else {
    labelFr = 'À approfondir';
    encouragementFr = 'Prenez le temps de lire les explications et utilisez le mode « Questions déjà vues » pour réviser vos erreurs.';
  }

  return {
    correctCount: clampedCorrect,
    totalCount,
    percentage,
    labelFr,
    encouragementFr
  };
}

export function computePoolStats(factSheets, questions, historyByQuestionId = {}) {
  const activeQuestions = (questions ?? []).filter((q) => q && q.isActive !== false);
  const activeIds = new Set(activeQuestions.map((q) => q.id));

  let seenQuestions = 0;
  let currentlyWrongQuestions = 0;
  let pastWrongQuestions = 0;

  for (const [questionId, entry] of Object.entries(historyByQuestionId)) {
    if (!activeIds.has(questionId)) continue;
    if ((entry?.timesSeen ?? 0) > 0) {
      seenQuestions += 1;
      if (!entry.lastWasCorrect) currentlyWrongQuestions += 1;
      if ((entry.timesWrong ?? 0) > 0) pastWrongQuestions += 1;
    }
  }

  return {
    totalFactSheets: (factSheets ?? []).length,
    totalQuestions: activeQuestions.length,
    seenQuestions,
    unseenQuestions: Math.max(0, activeQuestions.length - seenQuestions),
    currentlyWrongQuestions,
    pastWrongQuestions
  };
}
