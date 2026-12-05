// Load test for POST /api/v1/search/words: 50 different queries (Japanese words, kana and English glosses).
//
//   k6 run scripts/k6-search-words.js
//   k6 run -e BASE_URL=https://your-domain scripts/k6-search-words.js
//
// The run fails (non-zero exit code) if p95 is 200 ms or more, or if more than 1% of requests fail.
//
// The API limits each IP to 60 requests per minute by default, so this script would hit 429 almost
// immediately. Start the API with a higher limit for the test, for example:
//   TAKOBA_RATELIMIT_PERMINUTE=100000 ./mvnw spring-boot:run

import http from 'k6/http';
import { check } from 'k6';

const BASE_URL = __ENV.BASE_URL || 'http://localhost:8080';

const QUERIES = [
    // kanji words
    '食べる', '飲む', '水', '学校', '先生', '学生', '日本語', '勉強', '友達', '時間',
    '今日', '明日', '昨日', '天気', '電車', '会社', '仕事', '家族', '子供', '大きい',
    '小さい', '新しい', '古い', '高い', '安い', '美しい', '難しい', '簡単', '元気', '病院',
    // kana
    'ありがとう', 'こんにちは', 'さようなら', 'おいしい', 'たべる',
    // inflected text (exercises the Kuromoji fallback)
    '食べました', '行きません', '見ている', '読んだ',
    // English glosses
    'water', 'school', 'teacher', 'to eat', 'friend', 'weather', 'train', 'company', 'family', 'beautiful',
    // a short partial match
    '日本',
];

export const options = {
    scenarios: {
        search: {
            executor: 'constant-arrival-rate',
            rate: 20,
            timeUnit: '1s',
            duration: '30s',
            preAllocatedVUs: 10,
            maxVUs: 50,
        },
    },
    thresholds: {
        http_req_failed: ['rate<0.01'],
        http_req_duration: ['p(95)<200'],
    },
};

export default function () {
    const query = QUERIES[__ITER % QUERIES.length];
    const res = http.post(
        `${BASE_URL}/api/v1/search/words`,
        JSON.stringify({ query: query, language: 'English', no_english: false }),
        { headers: { 'Content-Type': 'application/json' }, tags: { name: 'search-words' } },
    );

    check(res, {
        'status is 200': (r) => r.status === 200,
        'has a words array': (r) => Array.isArray(r.json('words')),
    });
}
