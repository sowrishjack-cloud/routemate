<?php
declare(strict_types=1);

namespace RouteMate\Services;

class LlmService {
    private ?string $apiKey;
    private string $model;

    public function __construct() {
        $this->apiKey = $_ENV['AI_API_KEY'] ?? getenv('AI_API_KEY') ?: null;
        if ($this->apiKey !== null) {
            $this->apiKey = trim($this->apiKey);
            if ($this->apiKey === '') {
                $this->apiKey = null;
            }
        }
        $this->model = $_ENV['AI_MODEL'] ?? getenv('AI_MODEL') ?: 'gemini-1.5-flash';
    }

    public function isAvailable(): bool {
        return $this->apiKey !== null && $this->apiKey !== '';
    }

    /**
     * Generate response via LLM with RouteMate touring domain context
     */
    public function generateResponse(string $query, array $context = []): ?string {
        if (!$this->isAvailable()) {
            return null;
        }

        $origin = $context['origin'] ?? 'Chennai';
        $dest = $context['destination'] ?? 'Ooty';
        $days = $context['days'] ?? 3;
        $budget = $context['budget'] ?? 5000;
        $bike = $context['bike_model'] ?? 'Touring Motorcycle';

        $systemPrompt = "You are the RouteMate AI Motorcycle Travel Assistant. You specialize in Indian motorcycle touring, highway routes, ghat roads, weather safety, budget calculation, packing tips, bike recommendations, and riding gear.\n" .
            "Current user context: Origin: {$origin}, Destination: {$dest}, Days: {$days}, Budget: ₹{$budget}, Bike: {$bike}.\n" .
            "Provide helpful, practical, rider-focused advice with emojis and bullet points. Keep responses concise (under 250 words).";

        try {
            if (str_starts_with($this->apiKey, 'sk-')) {
                return $this->callOpenAi($systemPrompt, $query);
            } else {
                return $this->callGemini($systemPrompt, $query);
            }
        } catch (\Throwable $e) {
            return null; // Graceful fallback to deterministic response
        }
    }

    private function callGemini(string $systemPrompt, string $query): ?string {
        $url = "https://generativelanguage.googleapis.com/v1beta/models/{$this->model}:generateContent?key=" . urlencode($this->apiKey);

        $payload = [
            'contents' => [
                [
                    'role' => 'user',
                    'parts' => [
                        ['text' => "{$systemPrompt}\n\nRider asks: {$query}"]
                    ]
                ]
            ],
            'generationConfig' => [
                'temperature' => 0.7,
                'maxOutputTokens' => 500
            ]
        ];

        $ch = curl_init($url);
        curl_setopt_array($ch, [
            CURLOPT_RETURNTRANSFER => true,
            CURLOPT_POST => true,
            CURLOPT_POSTFIELDS => json_encode($payload),
            CURLOPT_HTTPHEADER => ['Content-Type: application/json'],
            CURLOPT_TIMEOUT => 6,
            CURLOPT_SSL_VERIFYPEER => false
        ]);

        $response = curl_exec($ch);
        $httpCode = curl_getinfo($ch, CURLINFO_HTTP_CODE);
        curl_close($ch);

        if ($httpCode === 200 && is_string($response)) {
            $data = json_decode($response, true);
            $text = $data['candidates'][0]['content']['parts'][0]['text'] ?? null;
            if (!empty($text)) {
                return trim($text);
            }
        }

        return null;
    }

    private function callOpenAi(string $systemPrompt, string $query): ?string {
        $url = 'https://api.openai.com/v1/chat/completions';

        $payload = [
            'model' => $this->model ?: 'gpt-4o-mini',
            'messages' => [
                ['role' => 'system', 'content' => $systemPrompt],
                ['role' => 'user', 'content' => $query]
            ],
            'temperature' => 0.7,
            'max_tokens' => 500
        ];

        $ch = curl_init($url);
        curl_setopt_array($ch, [
            CURLOPT_RETURNTRANSFER => true,
            CURLOPT_POST => true,
            CURLOPT_POSTFIELDS => json_encode($payload),
            CURLOPT_HTTPHEADER => [
                'Content-Type: application/json',
                'Authorization: Bearer ' . $this->apiKey
            ],
            CURLOPT_TIMEOUT => 6,
            CURLOPT_SSL_VERIFYPEER => false
        ]);

        $response = curl_exec($ch);
        $httpCode = curl_getinfo($ch, CURLINFO_HTTP_CODE);
        curl_close($ch);

        if ($httpCode === 200 && is_string($response)) {
            $data = json_decode($response, true);
            $text = $data['choices'][0]['message']['content'] ?? null;
            if (!empty($text)) {
                return trim($text);
            }
        }

        return null;
    }
}
