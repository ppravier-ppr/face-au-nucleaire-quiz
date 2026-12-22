/**
 * Quiz Face au Nucléaire — Web Application Controller
 * Consumes the exact same quiz_catalog.json schema as the native Android app.
 */

import {
  DEFAULT_QUIZ_SIZE,
  POOL_MODES,
  POOL_MODE_LIST,
  buildQuiz,
  computePoolStats,
  gradeQuiz,
  indexFactSheetsById
} from './quiz-engine.js';
import { createProgressStore } from './storage.js';

const DEFAULT_CATALOG_URL = './data/quiz_catalog.json';
const CHOICE_LETTERS = ['A', 'B', 'C', 'D'];
const VIEW_TITLES = {
  quiz: 'Quiz | Face au Nucléaire — Les Voix du Nucléaire',
  history: 'Historique | Face au Nucléaire — Les Voix du Nucléaire',
  settings: 'Paramètres | Face au Nucléaire — Les Voix du Nucléaire'
};

const dateFormatter = new Intl.DateTimeFormat('fr-FR', {
  day: '2-digit',
  month: '2-digit',
  year: 'numeric',
  hour: '2-digit',
  minute: '2-digit'
});

const store = createProgressStore();

const appState = {
  activeTab: 'quiz',
  catalogUrl: resolveCatalogUrl(),
  catalog: null,
  factSheetsById: new Map(),
  catalogLoading: true,
  catalogError: null,
  isReloadingCatalog: false,
  settingsBanner: null, // { text, type: 'success' | 'error' | 'info' }
  quiz: {
    preparedQuiz: null,
    currentIndex: 0,
    selectedDisplayIndex: null,
    answeredInputs: [],
    completedGrade: null,
    sessionSaved: false
  }
};

const viewRoot = document.getElementById('view-root');
const announcer = document.getElementById('live-announcer');
const navButtons = Array.from(document.querySelectorAll('.nav-btn'));
const sessionDialog = document.getElementById('session-detail-dialog');
const sessionDialogTitle = document.getElementById('session-detail-title');
const sessionDialogBody = document.getElementById('session-detail-body');
const resetDialog = document.getElementById('reset-confirm-dialog');

let announcerTimer = null;

function resolveCatalogUrl() {
  const params = new URLSearchParams(window.location.search);
  const queryUrl = params.get('catalog');
  if (queryUrl) {
    try {
      const parsed = new URL(queryUrl, window.location.href);
      if (parsed.protocol === 'https:' || parsed.origin === window.location.origin) {
        return parsed.toString();
      }
    } catch {
      // Ignore malformed query parameter and fall back to default.
    }
  }
  if (typeof window.QUIZ_CATALOG_URL === 'string' && window.QUIZ_CATALOG_URL.trim()) {
    return window.QUIZ_CATALOG_URL.trim();
  }
  return DEFAULT_CATALOG_URL;
}

function el(tag, attrs = {}, children = []) {
  const node = document.createElement(tag);
  for (const [key, value] of Object.entries(attrs)) {
    if (value === undefined || value === null || value === false) continue;
    if (key === 'className') {
      node.className = value;
    } else if (key === 'text') {
      node.textContent = value;
    } else if (key === 'dataset') {
      for (const [dk, dv] of Object.entries(value)) {
        node.dataset[dk] = dv;
      }
    } else if (key === 'onClick') {
      node.addEventListener('click', value);
    } else if (key === 'onChange') {
      node.addEventListener('change', value);
    } else if (value === true) {
      node.setAttribute(key, '');
    } else {
      node.setAttribute(key, String(value));
    }
  }
  for (const child of Array.isArray(children) ? children : [children]) {
    if (child === undefined || child === null || child === false) continue;
    node.append(child instanceof Node ? child : document.createTextNode(String(child)));
  }
  return node;
}

function svgIcon(pathData, size = 18) {
  const svg = document.createElementNS('http://www.w3.org/2000/svg', 'svg');
  svg.setAttribute('viewBox', '0 0 24 24');
  svg.setAttribute('width', String(size));
  svg.setAttribute('height', String(size));
  svg.setAttribute('aria-hidden', 'true');
  const path = document.createElementNS('http://www.w3.org/2000/svg', 'path');
  path.setAttribute('fill', 'currentColor');
  path.setAttribute('d', pathData);
  svg.append(path);
  return svg;
}

const ICONS = {
  check: 'M12 2a10 10 0 1 0 10 10A10 10 0 0 0 12 2Zm-1.2 14.5-4.3-4.3 1.4-1.4 2.9 2.9 5.9-5.9 1.4 1.4Z',
  cross: 'M12 2a10 10 0 1 0 10 10A10 10 0 0 0 12 2Zm4.2 12.8-1.4 1.4L12 13.4l-2.8 2.8-1.4-1.4 2.8-2.8-2.8-2.8 1.4-1.4 2.8 2.8 2.8-2.8 1.4 1.4-2.8 2.8Z',
  arrowRight: 'M12 4l-1.41 1.41L16.17 11H4v2h12.17l-5.58 5.59L12 20l8-8Z',
  openInNew: 'M19 19H5V5h7V3H5a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7h-2v7ZM14 3v2h3.59l-9.83 9.83 1.41 1.41L19 6.41V10h2V3Z',
  refresh: 'M17.65 6.35A7.96 7.96 0 0 0 12 4a8 8 0 1 0 7.73 10h-2.08A6 6 0 1 1 12 6a5.9 5.9 0 0 1 4.22 1.78L13 11h7V4Z',
  info: 'M12 2a10 10 0 1 0 10 10A10 10 0 0 0 12 2Zm1 15h-2v-6h2Zm0-8h-2V7h2Z',
  school: 'M5 13.18v4L12 21l7-3.82v-4L12 17ZM12 3 1 9l11 6 9-4.91V17h2V9Z',
  trash: 'M6 19a2 2 0 0 0 2 2h8a2 2 0 0 0 2-2V7H6ZM19 4h-3.5l-1-1h-5l-1 1H5v2h14Z',
  download: 'M5 20h14v-2H5Zm7-18v12.17l3.59-3.58L17 12l-5 5-5-5 1.41-1.41L11 14.17V2Z',
  upload: 'M5 20h14v-2H5Zm0-10h4v6h6v-6h4l-7-7Z',
  play: 'M8 5v14l11-7Z'
};

function announce(message) {
  if (!announcer) return;
  if (announcerTimer) clearTimeout(announcerTimer);
  announcer.textContent = '';
  announcerTimer = setTimeout(() => {
    announcer.textContent = message;
  }, 60);
}

function safeExternalUrl(rawUrl) {
  try {
    const parsed = new URL(rawUrl);
    if (parsed.protocol === 'https:' || parsed.protocol === 'http:') {
      return parsed.toString();
    }
  } catch {
    // Fallback below
  }
  return 'https://faceaunucleaire.fr/';
}

function verdictModifier(verdict) {
  const v = String(verdict ?? '').trim().toLowerCase();
  if (v === 'faux') return 'verdict-badge--faux';
  if (v === 'vrai') return 'verdict-badge--vrai';
  if (v === 'biaisé' || v === 'biaise') return 'verdict-badge--biaise';
  if (v === 'trompeur') return 'verdict-badge--trompeur';
  if (v === 'incomplet') return 'verdict-badge--incomplet';
  return '';
}

function makeVerdictBadge(verdict) {
  const label = String(verdict ?? '').trim();
  if (!label) return null;
  return el('span', {
    className: `verdict-badge ${verdictModifier(label)}`.trim(),
    text: label.toUpperCase()
  });
}

function installDialogLightDismissFallback(dialog) {
  if (!dialog || 'closedBy' in HTMLDialogElement.prototype) return;
  dialog.addEventListener('click', (event) => {
    if (event.target !== dialog) return;
    const rect = dialog.getBoundingClientRect();
    const isInsideContent =
      rect.top <= event.clientY &&
      event.clientY <= rect.top + rect.height &&
      rect.left <= event.clientX &&
      event.clientX <= rect.left + rect.width;
    if (!isInsideContent) {
      dialog.close();
    }
  });
}

function formatDate(timestamp) {
  if (!timestamp) return '—';
  return dateFormatter.format(new Date(timestamp));
}

function getCurrentPoolStats() {
  if (!appState.catalog) {
    return {
      totalFactSheets: 0,
      totalQuestions: 0,
      seenQuestions: 0,
      unseenQuestions: 0,
      currentlyWrongQuestions: 0,
      pastWrongQuestions: 0
    };
  }
  return computePoolStats(
    appState.catalog.factSheets,
    appState.catalog.questions,
    store.getState().history
  );
}

function startNewQuiz(modeOverride = null) {
  if (modeOverride) {
    store.setPoolMode(modeOverride);
  }
  const state = store.getState();
  const mode = modeOverride ?? state.poolMode;
  const preparedQuiz = buildQuiz({
    mode,
    questions: appState.catalog?.questions ?? [],
    factSheetsById: appState.factSheetsById,
    historyByQuestionId: state.history,
    quizSize: DEFAULT_QUIZ_SIZE
  });
  appState.quiz = {
    preparedQuiz,
    currentIndex: 0,
    selectedDisplayIndex: null,
    answeredInputs: [],
    completedGrade: null,
    sessionSaved: false
  };
}

async function loadCatalog({ forceReload = false } = {}) {
  if (forceReload) {
    appState.isReloadingCatalog = true;
    appState.settingsBanner = null;
    render();
  } else {
    appState.catalogLoading = true;
    appState.catalogError = null;
    render();
  }

  try {
    const response = await fetch(appState.catalogUrl, {
      cache: forceReload ? 'no-cache' : 'default'
    });
    if (!response.ok) {
      throw new Error(`HTTP ${response.status}`);
    }
    const payload = await response.json();
    if (!payload || !Array.isArray(payload.factSheets) || !Array.isArray(payload.questions)) {
      throw new Error('Format de catalogue invalide.');
    }

    appState.catalog = payload;
    appState.factSheetsById = indexFactSheetsById(payload.factSheets);
    appState.catalogError = null;

    if (forceReload) {
      store.setLastReloadAt(Date.now());
      appState.settingsBanner = {
        type: 'success',
        text: `Catalogue actualisé : ${payload.factSheets.length} fiches et ${payload.questions.length} questions (version ${payload.catalogVersion}).`
      };
      // Refresh an unstarted quiz so new questions appear right away.
      const q = appState.quiz;
      if (!q.completedGrade && q.answeredInputs.length === 0 && q.selectedDisplayIndex === null) {
        startNewQuiz();
      }
      announce(appState.settingsBanner.text);
    } else {
      startNewQuiz();
    }
  } catch (error) {
    const msg = `Impossible de charger le catalogue (${error.message}). Vérifiez votre connexion ou l’accessibilité du fichier quiz_catalog.json.`;
    if (forceReload) {
      appState.settingsBanner = { type: 'error', text: msg };
      announce(msg);
    } else {
      appState.catalogError = msg;
    }
  } finally {
    appState.catalogLoading = false;
    appState.isReloadingCatalog = false;
    render();
  }
}

function setActiveTab(tab, { focusHeading = true } = {}) {
  if (!Object.hasOwn(VIEW_TITLES, tab)) return;
  appState.activeTab = tab;
  document.title = VIEW_TITLES[tab];

  for (const btn of navButtons) {
    if (btn.dataset.tab === tab) {
      btn.setAttribute('aria-current', 'page');
    } else {
      btn.removeAttribute('aria-current');
    }
  }

  // If returning to an unstarted quiz after changing mode in Settings, refresh the draw.
  if (tab === 'quiz' && appState.catalog) {
    const savedMode = store.getState().poolMode;
    const q = appState.quiz;
    const isUnstarted = !q.completedGrade && q.answeredInputs.length === 0 && q.selectedDisplayIndex === null;
    if (isUnstarted && q.preparedQuiz && q.preparedQuiz.mode !== savedMode) {
      startNewQuiz(savedMode);
    }
  }

  render();
  if (focusHeading) {
    const heading = viewRoot.querySelector('h1');
    if (heading) heading.focus();
  }
}

function renderReviewCard(item, indexLabel) {
  const isCorrect = item.isCorrect;
  const verdictBadge = makeVerdictBadge(item.factSheetVerdict);
  return el(
    'li',
    { className: `review-card ${isCorrect ? 'review-card--correct' : 'review-card--wrong'}` },
    [
      el('div', { className: 'review-card-top' }, [
        el('span', { className: `review-card-status ${isCorrect ? 'review-card-status--correct' : 'review-card-status--wrong'}` }, [
          svgIcon(isCorrect ? ICONS.check : ICONS.cross, 18),
          `Question ${indexLabel}`
        ]),
        verdictBadge
      ]),
      el('p', { className: 'review-card-question', text: item.questionText }),
      el('p', {
        className: `review-answer ${isCorrect ? 'review-answer--correct' : 'review-answer--wrong'}`,
        text: `Votre réponse : ${item.selectedAnswerText}`
      }),
      !isCorrect
        ? el('p', {
            className: 'review-answer review-answer--correct',
            text: `Bonne réponse : ${item.correctAnswerText}`
          })
        : null,
      el('p', { className: 'review-explanation', text: item.explanation }),
      el(
        'a',
        {
          className: 'btn btn-link',
          href: safeExternalUrl(item.factSheetUrl),
          target: '_blank',
          rel: 'noopener noreferrer'
        },
        [svgIcon(ICONS.openInNew, 16), `Fiche : ${item.factSheetTitle}`]
      )
    ]
  );
}

function renderQuizView() {
  if (appState.catalogLoading) {
    return el('div', { className: 'loading-card', role: 'status' }, [
      el('div', { className: 'spinner', 'aria-hidden': 'true' }),
      el('p', { text: 'Préparation de vos 10 questions…' })
    ]);
  }

  if (appState.catalogError) {
    return el('section', { className: 'empty-card' }, [
      el('h1', { id: 'view-heading', tabindex: '-1', text: 'Catalogue inaccessible' }),
      el('p', { text: appState.catalogError }),
      el(
        'button',
        {
          type: 'button',
          className: 'btn btn-primary',
          onClick: () => loadCatalog({ forceReload: false })
        },
        [svgIcon(ICONS.refresh, 18), 'Réessayer']
      )
    ]);
  }

  const qState = appState.quiz;
  const prepared = qState.preparedQuiz;

  // Results Screen
  if (qState.completedGrade) {
    return renderQuizResults(qState.completedGrade, prepared.mode, qState.answeredInputs);
  }

  // Empty Pool Recovery
  if (!prepared || prepared.questions.length === 0) {
    return renderEmptyPool(prepared?.mode ?? store.getState().poolMode, prepared?.poolNotice);
  }

  const total = prepared.questions.length;
  const question = prepared.questions[qState.currentIndex];
  const isAnswered = qState.selectedDisplayIndex !== null;
  const isLast = qState.currentIndex >= total - 1;
  const modeInfo = POOL_MODES[prepared.mode];

  const nodes = [];

  // Mode + Counter header
  nodes.push(
    el('div', { className: 'quiz-header-row' }, [
      el('span', { className: 'pill pill--cream', text: modeInfo.titleFr }),
      el('span', { className: 'question-counter', text: `Question ${qState.currentIndex + 1} / ${total}` })
    ])
  );

  // Native Progress Bar
  nodes.push(
    el('progress', {
      className: 'quiz-progress',
      value: String(qState.currentIndex + 1),
      max: String(total),
      'aria-label': `Progression : question ${qState.currentIndex + 1} sur ${total}`
    })
  );

  // Fewer-than-requested notice
  if (prepared.poolNotice.type === 'fewer_than_requested' && qState.currentIndex === 0) {
    nodes.push(
      el('div', { className: 'notice-banner', role: 'status' }, [
        svgIcon(ICONS.info, 18),
        el('span', {
          text: `${prepared.poolNotice.availableCount} question(s) disponible(s) dans ce mode (sur ${prepared.poolNotice.requestedCount} demandées).`
        })
      ])
    );
  }

  // Category & Optional "À revoir" pill
  nodes.push(
    el('div', { className: 'badge-row' }, [
      el('span', { className: 'pill pill--teal', text: question.factSheetCategory }),
      question.wasPreviouslyWrong ? el('span', { className: 'pill pill--rose', text: 'À revoir' }) : null
    ])
  );

  // Question Prompt Card (single <h1> per view)
  nodes.push(
    el('div', { className: 'prompt-card' }, [
      el('h1', {
        id: 'question-heading',
        className: 'prompt-heading',
        tabindex: '-1',
        text: question.prompt
      })
    ])
  );

  // 4 Answer Options
  const choicesUl = el('ul', { className: 'choices-list' });
  question.displayChoices.forEach((choiceText, index) => {
    const isCorrectOpt = index === question.correctDisplayIndex;
    const isSelectedOpt = index === qState.selectedDisplayIndex;
    let stateClass = '';
    let statusIcon = null;

    if (isAnswered) {
      if (isCorrectOpt) {
        stateClass = 'choice-btn--correct';
        statusIcon = el('span', { className: 'choice-status-icon', 'aria-label': 'Bonne réponse' }, [
          svgIcon(ICONS.check, 22)
        ]);
      } else if (isSelectedOpt) {
        stateClass = 'choice-btn--wrong';
        statusIcon = el('span', { className: 'choice-status-icon', 'aria-label': 'Mauvaise réponse' }, [
          svgIcon(ICONS.cross, 22)
        ]);
      } else {
        stateClass = 'choice-btn--dimmed';
      }
    }

    const button = el(
      'button',
      {
        id: `choice-${index}`,
        type: 'button',
        className: `choice-btn ${stateClass}`.trim(),
        disabled: isAnswered,
        onClick: () => handleSelectAnswer(index)
      },
      [
        el('span', { className: 'choice-letter', 'aria-hidden': 'true', text: CHOICE_LETTERS[index] ?? String(index + 1) }),
        el('span', { className: 'choice-text', text: choiceText }),
        statusIcon
      ]
    );
    choicesUl.append(el('li', {}, [button]));
  });
  nodes.push(choicesUl);

  // Instant Explanation Card after answering
  if (isAnswered) {
    const wasCorrect = qState.selectedDisplayIndex === question.correctDisplayIndex;
    const detailsEl = question.factSheetSummaryShort
      ? el('details', { className: 'sheet-disclosure' }, [
          el('summary', { text: 'En bref (fiche Face au Nucléaire)' }),
          el('p', { className: 'sheet-disclosure-content', text: question.factSheetSummaryShort })
        ])
      : null;

    const explanationCard = el('section', { className: 'explanation-card', 'aria-label': 'Explication' }, [
      el('div', { className: 'explanation-top' }, [
        el('span', { className: `feedback-label ${wasCorrect ? 'feedback-label--correct' : 'feedback-label--wrong'}` }, [
          svgIcon(wasCorrect ? ICONS.check : ICONS.cross, 20),
          wasCorrect ? 'Bonne réponse !' : 'Pas tout à fait…'
        ]),
        makeVerdictBadge(question.factSheetVerdict)
      ]),
      el('p', { className: 'claim-title', text: `Idée reçue : « ${question.factSheetTitle} »` }),
      el('p', { className: 'explanation-text', text: question.explanation }),
      detailsEl,
      el(
        'a',
        {
          className: 'btn btn-outline btn-full',
          href: safeExternalUrl(question.factSheetUrl),
          target: '_blank',
          rel: 'noopener noreferrer'
        },
        [svgIcon(ICONS.openInNew, 18), 'Lire la fiche complète sur FaceAuNucleaire.fr']
      )
    ]);

    const nextBtn = el(
      'button',
      {
        id: 'btn-next-question',
        type: 'button',
        className: 'btn btn-primary btn-full',
        onClick: handleAdvanceOrFinish
      },
      [isLast ? 'Voir mon résultat' : 'Question suivante', svgIcon(ICONS.arrowRight, 20)]
    );

    nodes.push(explanationCard, nextBtn);
  }

  return el('div', { className: 'view-container' }, nodes);
}

function renderQuizResults(grade, mode, answers) {
  const circumference = 2 * Math.PI * 56;
  const dashOffset = circumference * (1 - grade.percentage / 100);
  const hasErrors = answers.some((item) => item.selectedDisplayIndex !== item.question.correctDisplayIndex);

  const svgNs = 'http://www.w3.org/2000/svg';
  const gaugeSvg = document.createElementNS(svgNs, 'svg');
  gaugeSvg.setAttribute('viewBox', '0 0 132 132');
  gaugeSvg.setAttribute('aria-hidden', 'true');

  const track = document.createElementNS(svgNs, 'circle');
  track.setAttribute('cx', '66');
  track.setAttribute('cy', '66');
  track.setAttribute('r', '56');
  track.setAttribute('class', 'score-gauge-track');

  const arc = document.createElementNS(svgNs, 'circle');
  arc.setAttribute('cx', '66');
  arc.setAttribute('cy', '66');
  arc.setAttribute('r', '56');
  arc.setAttribute('class', 'score-gauge-arc');
  arc.setAttribute('stroke-dasharray', String(circumference));
  arc.setAttribute('stroke-dashoffset', String(dashOffset));

  gaugeSvg.append(track, arc);

  const reviewItems = answers.map((item, idx) =>
    renderReviewCard(
      {
        questionText: item.question.prompt,
        selectedAnswerText: item.question.displayChoices[item.selectedDisplayIndex] ?? '',
        correctAnswerText: item.question.displayChoices[item.question.correctDisplayIndex] ?? '',
        isCorrect: item.selectedDisplayIndex === item.question.correctDisplayIndex,
        factSheetUrl: item.question.factSheetUrl,
        factSheetTitle: item.question.factSheetTitle,
        factSheetVerdict: item.question.factSheetVerdict,
        explanation: item.question.explanation
      },
      idx + 1
    )
  );

  return el('div', { className: 'view-container' }, [
    el('section', { className: 'hero-card hero-card--centered' }, [
      el('span', { className: 'pill pill--primary', text: POOL_MODES[mode].titleFr }),
      el('div', { className: 'score-gauge', role: 'img', 'aria-label': `Score : ${grade.correctCount} sur ${grade.totalCount}, soit ${grade.percentage} pour cent` }, [
        gaugeSvg,
        el('div', { className: 'score-gauge-text' }, [
          el('span', { className: 'score-gauge-value', text: `${grade.correctCount}/${grade.totalCount}` }),
          el('span', { className: 'score-gauge-pct', text: `${grade.percentage} %` })
        ])
      ]),
      el('h1', { id: 'results-heading', className: 'hero-title', tabindex: '-1', text: grade.labelFr }),
      el('p', { className: 'hero-encouragement', text: grade.encouragementFr })
    ]),
    el('div', { className: 'actions-stack' }, [
      el(
        'button',
        {
          id: 'btn-new-quiz',
          type: 'button',
          className: 'btn btn-primary btn-full',
          onClick: () => {
            startNewQuiz();
            render();
            viewRoot.querySelector('#question-heading')?.focus();
          }
        },
        [svgIcon(ICONS.refresh, 18), 'Nouveau quiz']
      ),
      hasErrors
        ? el(
            'button',
            {
              id: 'btn-practice-errors',
              type: 'button',
              className: 'btn btn-outline btn-full',
              onClick: () => {
                startNewQuiz('OLD_ONLY');
                render();
                viewRoot.querySelector('#question-heading')?.focus();
              }
            },
            [svgIcon(ICONS.school, 18), 'S’entraîner sur mes questions déjà vues']
          )
        : null
    ]),
    el('h2', { className: 'section-heading', text: 'Récapitulatif des réponses' }),
    el('ul', { className: 'review-list' }, reviewItems)
  ]);
}

function renderEmptyPool(mode, notice) {
  const modeInfo = POOL_MODES[mode];
  if (notice?.type === 'no_new_questions_left') {
    return el('section', { className: 'empty-card' }, [
      el('span', { className: 'pill pill--rose', text: modeInfo.titleFr }),
      el('h1', { id: 'empty-heading', tabindex: '-1', text: 'Toutes les questions ont été vues !' }),
      el('p', {
        text: 'Vous avez déjà répondu à l’ensemble des questions du catalogue actuel. Passez en mode entraînement pour consolider vos réponses ou réinitialisez l’historique.'
      }),
      el('div', { className: 'actions-stack actions-stack--compact' }, [
        el('button', {
          type: 'button',
          className: 'btn btn-primary btn-full',
          onClick: () => {
            startNewQuiz('OLD_ONLY');
            render();
          }
        }, 'Réviser les questions déjà vues'),
        el('button', {
          type: 'button',
          className: 'btn btn-outline btn-full',
          onClick: () => {
            startNewQuiz('MIXED');
            render();
          }
        }, 'Passer au mode « Nouvelles et déjà vues »'),
        el('button', {
          type: 'button',
          className: 'btn btn-danger-outline btn-full',
          onClick: () => resetDialog.showModal()
        }, 'Réinitialiser l’historique')
      ])
    ]);
  }

  if (notice?.type === 'no_history_yet') {
    return el('section', { className: 'empty-card' }, [
      el('span', { className: 'pill pill--rose', text: modeInfo.titleFr }),
      el('h1', { id: 'empty-heading', tabindex: '-1', text: 'Aucune question déjà vue' }),
      el('p', {
        text: 'Complétez d’abord un premier quiz avec de nouvelles questions pour constituer votre historique de révision.'
      }),
      el('button', {
        type: 'button',
        className: 'btn btn-primary',
        onClick: () => {
          startNewQuiz('NEW_ONLY');
          render();
        }
      }, 'Démarrer avec de nouvelles questions')
    ]);
  }

  return el('section', { className: 'empty-card' }, [
    el('h1', { id: 'empty-heading', tabindex: '-1', text: 'Aucune question disponible' }),
    el('p', { text: 'Impossible de charger les questions pour le moment.' })
  ]);
}

function renderHistoryView() {
  const state = store.getState();
  const stats = getCurrentPoolStats();
  const sessions = state.sessions;
  const percentages = sessions
    .filter((s) => s.totalQuestions > 0)
    .map((s) => Math.round((s.score / s.totalQuestions) * 100));
  const avgPct = percentages.length
    ? Math.round(percentages.reduce((sum, v) => sum + v, 0) / percentages.length)
    : 0;
  const bestPct = percentages.length ? Math.max(...percentages) : 0;

  const sessionListNode = sessions.length === 0
    ? el('section', { className: 'empty-card' }, [
        el('h2', { text: 'Aucun quiz terminé pour le moment' }),
        el('p', {
          text: 'Terminez une série de 10 questions dans l’onglet Quiz pour enregistrer votre score et débloquer la révision de vos erreurs.'
        }),
        el('button', {
          type: 'button',
          className: 'btn btn-primary',
          onClick: () => setActiveTab('quiz')
        }, 'Aller au quiz')
      ])
    : el(
        'ul',
        { className: 'session-list' },
        sessions.map((session) =>
          el('li', {}, [
            el(
              'button',
              {
                type: 'button',
                className: 'session-btn',
                onClick: () => openSessionDetail(session)
              },
              [
                el('div', { className: 'session-row' }, [
                  el('span', { className: 'session-date', text: formatDate(session.completedAt) }),
                  el('span', { className: 'pill pill--cream', text: `${session.score} / ${session.totalQuestions}` })
                ]),
                el('div', { className: 'session-row' }, [
                  el('span', { className: 'session-grade', text: session.gradeLabel }),
                  el('span', { className: 'session-mode', text: POOL_MODES[session.poolMode]?.titleFr ?? session.poolMode })
                ])
              ]
            )
          ])
        )
      );

  return el('div', { className: 'view-container' }, [
    el('section', { className: 'hero-card' }, [
      el('h1', { id: 'history-heading', className: 'hero-title', tabindex: '-1', text: 'Votre progression' }),
      el('div', { className: 'stats-grid' }, [
        el('div', { className: 'stat-item' }, [
          el('span', { className: 'stat-value', text: String(sessions.length) }),
          el('span', { className: 'stat-label', text: sessions.length <= 1 ? 'Quiz joué' : 'Quiz joués' })
        ]),
        el('div', { className: 'stat-item' }, [
          el('span', { className: 'stat-value', text: `${avgPct} %` }),
          el('span', { className: 'stat-label', text: 'Moyenne' })
        ]),
        el('div', { className: 'stat-item' }, [
          el('span', { className: 'stat-value', text: `${bestPct} %` }),
          el('span', { className: 'stat-label', text: 'Meilleur score' })
        ])
      ]),
      el('div', { className: 'mastery-block' }, [
        el('div', { className: 'mastery-row' }, [
          el('span', { text: 'Questions explorées' }),
          el('strong', { text: `${stats.seenQuestions} / ${stats.totalQuestions}` })
        ]),
        el('progress', {
          className: 'mastery-progress',
          value: String(stats.seenQuestions),
          max: String(Math.max(1, stats.totalQuestions)),
          'aria-label': `Questions explorées : ${stats.seenQuestions} sur ${stats.totalQuestions}`
        }),
        stats.currentlyWrongQuestions > 0
          ? el('div', { className: 'badge-row' }, [
              el('span', {
                className: 'pill pill--rose',
                text: `${stats.currentlyWrongQuestions} question(s) à revoir en priorité`
              })
            ])
          : null
      ])
    ]),
    el('h2', { className: 'section-heading', text: 'Sessions récentes' }),
    sessionListNode
  ]);
}

function renderSettingsView() {
  const state = store.getState();
  const stats = getCurrentPoolStats();
  const fileInput = el('input', {
    id: 'import-progress-input',
    type: 'file',
    accept: 'application/json,.json',
    className: 'visually-hidden',
    onChange: handleImportFile
  });

  const banner = appState.settingsBanner
    ? el('div', {
        className: `notice-banner ${appState.settingsBanner.type === 'error' ? 'notice-banner--error' : appState.settingsBanner.type === 'success' ? 'notice-banner--success' : ''}`.trim(),
        role: appState.settingsBanner.type === 'error' ? 'alert' : 'status',
        text: appState.settingsBanner.text
      })
    : null;

  const memoryNotice = store.isUsingMemoryFallback()
    ? el('div', {
        className: 'notice-banner',
        role: 'status',
        text: 'Le stockage local du navigateur est indisponible : votre progression sera conservée uniquement pendant cette session.'
      })
    : null;

  const modeFieldset = el('fieldset', { className: 'mode-fieldset' }, [
    el('legend', { className: 'mode-legend', text: 'Mode de sélection des questions' }),
    ...POOL_MODE_LIST.map((mode) => {
      const inputId = `mode-${mode.id.toLowerCase()}`;
      const badgeText = mode.id === 'NEW_ONLY'
        ? `${stats.unseenQuestions} nouvelle(s)`
        : mode.id === 'MIXED'
          ? `${stats.totalQuestions} disponibles`
          : `${stats.seenQuestions} vue(s) dont ${stats.currentlyWrongQuestions} à revoir`;

      return el('label', { className: 'mode-card', for: inputId }, [
        el('input', {
          id: inputId,
          type: 'radio',
          name: 'pool-mode',
          value: mode.id,
          checked: state.poolMode === mode.id,
          onChange: () => {
            store.setPoolMode(mode.id);
            announce(`Mode sélectionné : ${mode.titleFr}.`);
            render();
          }
        }),
        el('span', { className: 'mode-card-body' }, [
          el('span', { className: 'mode-card-title', text: mode.titleFr }),
          el('span', { className: 'mode-card-desc', text: mode.descriptionFr }),
          el('span', { className: 'pill pill--cream', text: badgeText })
        ])
      ]);
    })
  ]);

  return el('div', { className: 'view-container' }, [
    el('h1', { id: 'settings-heading', className: 'view-title', tabindex: '-1', text: 'Paramètres' }),
    banner,
    memoryNotice,
    modeFieldset,
    el(
      'button',
      {
        id: 'btn-launch-selected-mode',
        type: 'button',
        className: 'btn btn-primary btn-full',
        onClick: () => {
          startNewQuiz(store.getState().poolMode);
          setActiveTab('quiz');
        }
      },
      [svgIcon(ICONS.play, 18), 'Lancer un quiz avec ce mode']
    ),
    el('h2', { className: 'section-heading', text: 'Contenu Face au Nucléaire' }),
    el('section', { className: 'settings-card' }, [
      el('p', {
        className: 'settings-card-meta',
        text: `${stats.totalFactSheets} fiches sourcées • ${stats.totalQuestions} questions QCM`
      }),
      appState.catalog?.catalogVersion
        ? el('p', {
            className: 'settings-card-meta',
            text: `Version du catalogue : ${appState.catalog.catalogVersion}`
          })
        : null,
      state.lastReloadAt > 0
        ? el('p', {
            className: 'settings-card-meta',
            text: `Dernière actualisation : ${formatDate(state.lastReloadAt)}`
          })
        : null,
      el(
        'button',
        {
          id: 'btn-reload-catalog',
          type: 'button',
          className: 'btn btn-outline btn-full',
          disabled: appState.isReloadingCatalog,
          onClick: () => loadCatalog({ forceReload: true })
        },
        [
          svgIcon(ICONS.refresh, 18),
          appState.isReloadingCatalog ? 'Actualisation en cours…' : 'Actualiser le catalogue'
        ]
      )
    ]),
    el('h2', { className: 'section-heading', text: 'Sauvegarde et historique' }),
    el('section', { className: 'settings-card' }, [
      el('p', {
        className: 'settings-card-meta',
        text: 'Exportez votre progression en JSON pour la transférer vers un autre navigateur ou la conserver.'
      }),
      el('div', { className: 'settings-btn-row' }, [
        el(
          'button',
          {
            id: 'btn-export-progress',
            type: 'button',
            className: 'btn btn-outline',
            onClick: handleExportProgress
          },
          [svgIcon(ICONS.download, 18), 'Exporter ma progression']
        ),
        el(
          'button',
          {
            id: 'btn-import-progress',
            type: 'button',
            className: 'btn btn-outline',
            onClick: () => fileInput.click()
          },
          [svgIcon(ICONS.upload, 18), 'Importer une progression']
        )
      ]),
      fileInput,
      el(
        'button',
        {
          id: 'btn-open-reset-dialog',
          type: 'button',
          className: 'btn btn-danger-outline btn-full',
          onClick: () => resetDialog.showModal()
        },
        [svgIcon(ICONS.trash, 18), 'Réinitialiser l’historique et les scores']
      )
    ]),
    el('section', { className: 'about-card' }, [
      el('div', { className: 'about-logos' }, [
        el('img', {
          src: './assets/logo-voix-white.png',
          alt: 'Logo Les Voix du Nucléaire',
          width: '480',
          height: '186',
          className: 'about-logo-voix'
        }),
        el('img', {
          src: './assets/logo-fan-white.png',
          alt: 'Logo Face au Nucléaire',
          width: '922',
          height: '438',
          className: 'about-logo-fan'
        })
      ]),
      el('p', { className: 'about-heading', text: 'Les Voix du Nucléaire — Version web pilote membres' }),
      el('p', {
        className: 'about-text',
        text: 'Application web partageant la même banque de questions QCM (quiz_catalog.json) que l’application Android. Aucune donnée personnelle n’est envoyée vers un serveur.'
      }),
      el('div', { className: 'about-links' }, [
        el('a', {
          href: 'https://faceaunucleaire.fr/',
          target: '_blank',
          rel: 'noopener noreferrer',
          text: 'FaceAuNucleaire.fr'
        }),
        el('a', {
          href: 'https://www.voix-du-nucleaire.org/',
          target: '_blank',
          rel: 'noopener noreferrer',
          text: 'Voix du Nucléaire'
        })
      ])
    ])
  ]);
}

function handleSelectAnswer(displayIndex) {
  const qState = appState.quiz;
  if (qState.selectedDisplayIndex !== null || qState.completedGrade) return;
  const question = qState.preparedQuiz.questions[qState.currentIndex];
  if (!question || displayIndex < 0 || displayIndex >= question.displayChoices.length) return;

  qState.selectedDisplayIndex = displayIndex;
  const isCorrect = displayIndex === question.correctDisplayIndex;
  const rightText = question.displayChoices[question.correctDisplayIndex];
  announce(
    isCorrect
      ? `Bonne réponse ! ${question.explanation}`
      : `Mauvaise réponse. La bonne réponse est : ${rightText}. ${question.explanation}`
  );
  render();
  document.getElementById('btn-next-question')?.focus();
}

function handleAdvanceOrFinish() {
  const qState = appState.quiz;
  const prepared = qState.preparedQuiz;
  if (!prepared || qState.selectedDisplayIndex === null) return;

  const question = prepared.questions[qState.currentIndex];
  const updatedAnswers = [
    ...qState.answeredInputs,
    { question, selectedDisplayIndex: qState.selectedDisplayIndex }
  ];

  if (qState.currentIndex + 1 < prepared.questions.length) {
    qState.answeredInputs = updatedAnswers;
    qState.currentIndex += 1;
    qState.selectedDisplayIndex = null;
    render();
    document.getElementById('question-heading')?.focus();
    window.scrollTo({ top: 0, behavior: 'smooth' });
  } else {
    const correctCount = updatedAnswers.filter(
      (item) => item.selectedDisplayIndex === item.question.correctDisplayIndex
    ).length;
    const grade = gradeQuiz(correctCount, updatedAnswers.length);

    qState.answeredInputs = updatedAnswers;
    qState.completedGrade = grade;
    if (!qState.sessionSaved) {
      store.recordCompletedSession({
        mode: prepared.mode,
        answers: updatedAnswers,
        grade
      });
      qState.sessionSaved = true;
    }

    announce(`Quiz terminé. Score : ${grade.correctCount} sur ${grade.totalCount}, ${grade.labelFr}.`);
    render();
    document.getElementById('results-heading')?.focus();
    window.scrollTo({ top: 0, behavior: 'smooth' });
  }
}

function openSessionDetail(session) {
  sessionDialogTitle.textContent = `Détail du quiz — ${session.score} / ${session.totalQuestions} (${session.gradeLabel})`;
  sessionDialogBody.replaceChildren(
    el('p', {
      className: 'settings-card-meta',
      text: `${formatDate(session.completedAt)} • ${POOL_MODES[session.poolMode]?.titleFr ?? session.poolMode}`
    }),
    el(
      'ul',
      { className: 'review-list' },
      session.answers.map((ans, idx) => renderReviewCard(ans, idx + 1))
    )
  );
  sessionDialog.showModal();
}

function handleExportProgress() {
  const snapshot = store.exportJson();
  const blob = new Blob([snapshot], { type: 'application/json;charset=utf-8' });
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  const day = new Date().toISOString().slice(0, 10);
  a.href = url;
  a.download = `quiz-face-au-nucleaire-progression-${day}.json`;
  document.body.append(a);
  a.click();
  a.remove();
  URL.revokeObjectURL(url);
  appState.settingsBanner = { type: 'success', text: 'Sauvegarde JSON exportée avec succès.' };
  announce(appState.settingsBanner.text);
  render();
}

async function handleImportFile(event) {
  const file = event.target.files?.[0];
  event.target.value = '';
  if (!file) return;

  try {
    const raw = await file.text();
    const restored = store.importJson(raw);
    appState.settingsBanner = {
      type: 'success',
      text: `Progression importée (${restored.sessions.length} quiz, ${Object.keys(restored.history).length} questions mémorisées).`
    };
    startNewQuiz(restored.poolMode);
    announce(appState.settingsBanner.text);
  } catch (error) {
    appState.settingsBanner = { type: 'error', text: error.message };
    announce(error.message);
  }
  render();
}

function render() {
  let content;
  if (appState.activeTab === 'history') {
    content = renderHistoryView();
  } else if (appState.activeTab === 'settings') {
    content = renderSettingsView();
  } else {
    content = renderQuizView();
  }
  viewRoot.replaceChildren(content);
}

// Wire navigation buttons
for (const btn of navButtons) {
  btn.addEventListener('click', () => {
    setActiveTab(btn.dataset.tab);
  });
}

// Wire native <dialog> light-dismiss fallback (Safari)
installDialogLightDismissFallback(sessionDialog);
installDialogLightDismissFallback(resetDialog);

// Handle reset confirmation dialog result
resetDialog.addEventListener('close', () => {
  if (resetDialog.returnValue === 'confirm') {
    store.resetProgress();
    appState.settingsBanner = { type: 'success', text: 'Historique et scores réinitialisés.' };
    startNewQuiz('NEW_ONLY');
    store.setPoolMode('NEW_ONLY');
    announce(appState.settingsBanner.text);
    render();
  }
  resetDialog.returnValue = '';
});

// Boot app
document.title = VIEW_TITLES.quiz;
loadCatalog();
