// === LICENSE_START ===
// # LICENSE
// 
// This software is licensed only under the T. Hino Commercial License
// (THCL) v1.0. Use, copying, modification, distribution, academic use,
// commercial use, and use by corporations or legal entities require
// compliance with the terms below.
// 
// ---
// 
// ## T. Hino Commercial License (THCL) v1.0
// 
// Copyright (c) 2026 T. Hino. All rights reserved.
// 
// This license governs the use of ProgramLanguageLogicConvertor
// (hereinafter "the Software"), developed by T. Hino (hereinafter "the Author").
// 
// 1. Grant of License
//    Any person or entity wishing to use, copy, modify, distribute, or
//    otherwise handle the Software must submit a usage application to the
//    Author and obtain written or electronic approval before a license is
//    granted.
//    Any use without such approval shall be deemed copyright infringement.
// 
//    Electronic records include:
//    - Email
//    - Comments made by the Author on the Software's repository
// 
// 2. License Term
//    The license is valid for one (1) year from the date of grant.
//    To continue use, a renewal application must be submitted to the Author
//    no later than thirty (30) days before expiration, and re-approval must
//    be obtained.
// 
// 3. License Fee
//    The license fee shall be determined separately by mutual agreement
//    between the Author and the licensee.
//    If the license is granted free of charge, such agreement shall be
//    explicitly stated in writing or electronic record.
//    The Author reserves the right to set a new license fee upon each renewal.
// 
// 4. Effect of License Expiration
//    If renewal is not approved, the license to use the Software itself
//    shall expire at the end of the license term.
//    However, any output or deliverables (e.g., converted source code)
//    generated using the Software during the valid license period may
//    continue to be used after license expiration.
// 
// 5. Restriction on Modification and Redistribution
//    Any modification or redistribution of the Software requires separate
//    written or electronic approval from the Author.
//    Use, distribution, or publication of modified versions without such
//    approval shall constitute a violation of this license.
// 
// 6. Retention of Copyright Notice
//    The following copyright notice must be retained in all copies and
//    derivative works of the Software:
// 
//    "Copyright (c) 2026 T. Hino. Licensed under THCL."
// 
//    The method of retention shall be as follows depending on usage:
// 
//    (a) When copying or modifying source code:
//        The above notice must be included in a comment at the top of
//        each source file.
// 
//    (b) When distributing in binary or executable form:
//        At least one of the following must be satisfied:
//        - Include the above notice in the application's About dialog
//        - Include the above notice in documentation (e.g., README)
//          bundled with the distribution
// 
//    (c) When used as an internal tool or system:
//        The above notice must be included in the help screen or
//        version information screen of the system.
// 
//    Modification or deletion of the above notice shall constitute
//    a violation of this license.
// 
// 7. Disclaimer
//    The Software is provided "as is" without warranty of any kind.
//    The Author shall not be liable for any damages arising from the
//    use of the Software.
// 
// 8. Citation Requirement for Academic Use
//    When the logic, algorithms, or design concepts of the Software are
//    used or referenced in papers, technical documents, academic presentations,
//    or similar works, the Author and the Software must be explicitly cited
//    in the following format:
// 
//    [Citation Format]
//    T. Hino, "ProgramLanguageLogicConvertor", GitHub,
//    https://github.com/takahino/ProgramLanguageLogicConvertor, [Date Accessed]
// 
//    Academic use without proper citation shall constitute a violation
//    of this license.
//    If a citation is made, it is recommended that the Author be notified
//    via email or a repository Issue.
// 
// ---
// 
// Contact  : takahino@ymail.ne.jp
// Inquiries: https://github.com/takahino/ProgramLanguageLogicConvertor/issues
// Repository: https://github.com/takahino/ProgramLanguageLogicConvertor
// 
// ---
// 
// ## Applicable License
// 
// All use cases are governed by THCL v1.0. A usage application and approval
// from the Author are required before use unless the Author has separately
// granted permission in writing or electronic record.
// === LICENSE_END ===

package io.github.takahino.cpp2csharp.matcher;

import io.github.takahino.cpp2csharp.rule.ConversionRule;
import io.github.takahino.cpp2csharp.rule.ConversionToken;
import io.github.takahino.cpp2csharp.matcher.ReceiverValidator;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * 変換ルールの from パターンをフラットなトークン列に対してマッチングするクラス。
 *
 * <h2>マッチングアルゴリズム</h2>
 * <p>
 * from パターンのトークンをソース先頭から順にマッチさせる。 {@code ABSTRACT_PARAM[nn]}
 * トークンに遭遇した場合、<strong>括弧深さを考慮した</strong> アンカー探索を行う。
 * </p>
 *
 * <h3>括弧深さ考慮マッチング</h3>
 * <p>
 * ABSTRACT_PARAM の次に来る具体トークン（アンカー）を探す際、 深さが 0 の位置でのみアンカーと判定する。 これにより
 * {@code sin(CreateMessage(a, b))} のようなネストした式でも、 正しく
 * {@code CreateMessage(a, b)} 全体をキャプチャできる。
 * </p>
 *
 * <ul>
 * <li>{@code (} {@code [} {@code {}: 深さ++</li>
 * <li>{@code )} {@code ]} {@code }}: 深さ==0 かつアンカーなら確定、深さ&gt;0 なら深さ--</li>
 * </ul>
 */
public class PatternMatcher {

	/**
	 * RECEIVER キャプチャの AST 妥当性検証器。null の場合はプリフィルタのみ使用（診断モード相当）。
	 */
	private final ReceiverValidator receiverValidator;

	/**
	 * デフォルトコンストラクタ。ReceiverValidator なし（プリフィルタのみ）。
	 */
	public PatternMatcher() {
		this(null);
	}

	/**
	 * コンストラクタ。ReceiverValidator を注入する。
	 *
	 * @param receiverValidator
	 *            RECEIVER キャプチャの妥当性検証器（null の場合はプリフィルタのみ使用）
	 */
	public PatternMatcher(ReceiverValidator receiverValidator) {
		this.receiverValidator = receiverValidator;
	}

	/**
	 * B1: 先頭トークンインデックス。
	 *
	 * <p>
	 * <strong>なぜ追加したか</strong>: ルールが将来 5000+ に増えると、 旧実装の「全ルール × 全開始位置」走査（O(R × T ×
	 * P)）で性能が劣化する。 ルールを先頭トークン（具体 or 抽象）で分類しておくことで、 各位置で試行するルール数を大幅に絞り込める（O(R×T) →
	 * 実用上 O(T)）。
	 * </p>
	 *
	 * <p>
	 * IdentityHashMap でルールリストの参照同一性をキーにキャッシュするため、 ルールセットが変わらない限り再ビルドコストはかからない。
	 * </p>
	 */
	private record RuleIndex(Map<String, List<ConversionRule>> concreteHead, List<ConversionRule> abstractHead) {
	}

	private final IdentityHashMap<List<ConversionRule>, RuleIndex> indexCache = new IdentityHashMap<>();

	/**
	 * 診断モード: true のとき RECEIVER の isValidReceiverCapture をスキップし、
	 * 括弧始まりの式などもレシーバーとして許可する（診断候補の網羅用）。
	 */
	private boolean diagnosticMode = false;

	/**
	 * 直近の {@link #matchAt} の試行で読んだトークンの最大位置（{@code tokens.size()} は「末尾まで読んだ」）。
	 *
	 * <p>
	 * <strong>なぜ追加したか</strong>: 1 つの開始位置の試行結果は、その位置から hi までのトークン（と RECEIVER
	 * が見る直前の 1 トークン）だけで決まる。Transformer はこれを記録し、置換箇所まで読んでいなかった開始位置の
	 * 結果を次のパスでも使い回す（差分再マッチ）。大きめに記録するのは安全側（再マッチが増えるだけ）。
	 * </p>
	 */
	private int hi;

	private void touch(int i) {
		if (i > hi) {
			hi = i;
		}
	}

	/**
	 * 開始位置 {@code startIdx} で全候補ルールを試し、成功したマッチを {@code out} に追加する。
	 *
	 * @return この位置の試行全体で読んだトークンの最大位置
	 */
	public int matchAt(List<ConversionRule> rules, List<String> tokens, int startIdx, List<MatchResult> out) {
		hi = startIdx;
		if (rules.isEmpty()) {
			return hi;
		}
		RuleIndex index = buildIndex(rules);
		List<ConversionRule> concrete = index.concreteHead().get(tokens.get(startIdx));
		if (concrete != null) {
			for (ConversionRule rule : concrete) {
				tryMatch(rule, rule.getFromTokens(), tokens, startIdx).ifPresent(out::add);
			}
		}
		for (ConversionRule rule : index.abstractHead()) {
			tryMatch(rule, rule.getFromTokens(), tokens, startIdx).ifPresent(out::add);
		}
		return hi;
	}

	/**
	 * 全てのルールをトークンリストに対して試行し、マッチ結果を全て返す。
	 *
	 * <p>
	 * マッチ件数ごとの解釈:
	 * </p>
	 * <ul>
	 * <li>0件: 変換対象外</li>
	 * <li>1件: 変換実施</li>
	 * <li>2件以上: 曖昧マッチとしてエラー記録し変換しない</li>
	 * </ul>
	 *
	 * @param rules
	 *            試行する変換ルールリスト
	 * @param tokens
	 *            フラットなトークン文字列リスト
	 * @return 全マッチ結果のリスト
	 */
	public List<MatchResult> matchAll(List<ConversionRule> rules, List<String> tokens) {
		List<MatchResult> results = new ArrayList<>();
		if (rules.isEmpty() || tokens.isEmpty()) {
			return results;
		}
		RuleIndex index = buildIndex(rules);
		for (int startIdx = 0; startIdx < tokens.size(); startIdx++) {
			String firstToken = tokens.get(startIdx);
			// 具体トークン始まりルール: 先頭トークンが一致するルールのみ試行
			List<ConversionRule> concrete = index.concreteHead().get(firstToken);
			if (concrete != null) {
				for (ConversionRule rule : concrete) {
					tryMatch(rule, rule.getFromTokens(), tokens, startIdx).ifPresent(results::add);
				}
			}
			// 抽象トークン始まりルール: 全位置で試行
			for (ConversionRule rule : index.abstractHead()) {
				tryMatch(rule, rule.getFromTokens(), tokens, startIdx).ifPresent(results::add);
			}
		}
		return results;
	}

	/**
	 * B1: ルールリストに対する先頭トークンインデックスを構築する（IdentityHashMap でキャッシュ）。
	 *
	 * <p>
	 * <strong>なぜ追加したか</strong>: {@link #matchAll} が各開始位置で試行するルールを絞り込むために
	 * 必要。具体トークン始まりルールは {@code concreteHead} に入れ、位置のトークンと一致する場合だけ試行する。
	 * 抽象トークン始まりルール（ABSTRACT_PARAM / RECEIVER）は絞り込み不可なので {@code abstractHead}
	 * として全位置で試行する。
	 * </p>
	 */
	private RuleIndex buildIndex(List<ConversionRule> rules) {
		return indexCache.computeIfAbsent(rules, rl -> {
			Map<String, List<ConversionRule>> concreteHead = new LinkedHashMap<>();
			List<ConversionRule> abstractHead = new ArrayList<>();
			for (ConversionRule rule : rl) {
				if (rule.getFromTokens().isEmpty())
					continue;
			ConversionToken first = rule.getFromTokens().get(0);
			if (first.isAbstractParam() || first.isAbstractTokenParam() || first.isReceiverParam()) {
				abstractHead.add(rule);
			} else {
					concreteHead.computeIfAbsent(first.getValue(), k -> new ArrayList<>()).add(rule);
				}
			}
			return new RuleIndex(concreteHead, abstractHead);
		});
	}

	/**
	 * 診断用: RECEIVER の isValidReceiverCapture をスキップしてマッチする。 括弧始まりの式 {@code ("")},
	 * {@code (1+2)}, {@code (this.m_str)} 等も 診断候補として検出できる。
	 *
	 * @param rules
	 *            試行する変換ルールリスト
	 * @param tokens
	 *            フラットなトークン文字列リスト
	 * @return 全マッチ結果のリスト
	 */
	public List<MatchResult> matchAllForDiagnostic(List<ConversionRule> rules, List<String> tokens) {
		this.diagnosticMode = true;
		try {
			return matchAll(rules, tokens);
		} finally {
			this.diagnosticMode = false;
		}
	}

	/**
	 * 単一ルールをトークンリストに対してマッチングし、全マッチ位置を返す。
	 *
	 * @param rule
	 *            変換ルール
	 * @param tokens
	 *            フラットなトークン文字列リスト
	 * @return このルールに対するマッチ結果リスト
	 */
	public List<MatchResult> matchRule(ConversionRule rule, List<String> tokens) {
		List<MatchResult> results = new ArrayList<>();
		List<ConversionToken> pattern = rule.getFromTokens();

		if (pattern.isEmpty() || tokens.isEmpty()) {
			return results;
		}

		// トークン列の各開始位置でパターンマッチを試みる
		for (int startIdx = 0; startIdx < tokens.size(); startIdx++) {
			Optional<MatchResult> match = tryMatch(rule, pattern, tokens, startIdx);
			match.ifPresent(results::add);
		}
		return results;
	}

	/**
	 * 指定した開始位置からパターンのマッチを試みる。
	 *
	 * @param rule
	 *            変換ルール
	 * @param pattern
	 *            from パターンのトークンリスト
	 * @param tokens
	 *            フラットなトークン文字列リスト
	 * @param startIdx
	 *            開始インデックス
	 * @return マッチ成功時は {@link MatchResult}、失敗時は空の Optional
	 */
	private Optional<MatchResult> tryMatch(ConversionRule rule, List<ConversionToken> pattern, List<String> tokens,
			int startIdx) {
		caps.clear();
		int endIdx = matchRecursive(pattern, 0, tokens, startIdx);
		if (endIdx < 0) {
			return Optional.empty();
		}
		// 成功したときだけ、従来の「キー → トークン列のコピー」形式に変換する（公開 API は変えない）
		Map<Integer, List<String>> captures = new HashMap<>();
		for (int i = 0; i < caps.len; i++) {
			captures.put(caps.key(i), new ArrayList<>(tokens.subList(caps.start(i), caps.end(i))));
		}
		return Optional.of(new MatchResult(rule, captures, startIdx, endIdx));
	}

	/** {@link #tryGroupReference} の戻り値: 未キャプチャ（探索を続ける）。 */
	private static final int NOT_CAPTURED = Integer.MIN_VALUE;

	/**
	 * 試行中のキャプチャ（キー・開始位置・終了位置）のスタック。
	 *
	 * <p>
	 * <strong>なぜこの形か</strong>: 従来は候補ごとにキャプチャ表（HashMap）とトークン列（ArrayList）をコピーしていた。
	 * 候補の大半は失敗して捨てられるため、確保と GC が照合の主な負荷になっていた。位置だけを積み、失敗したら
	 * {@link #truncate} で長さを戻す（Rust 版の {@code match_from} と同じ方式）。トークン列は試行中に変化しないので、
	 * 位置で持っても内容で持っても結果は同じ。
	 * </p>
	 */
	private static final class CaptureStack {
		private int[] data = new int[24];
		int len;

		void clear() {
			len = 0;
		}

		void push(int key, int start, int end) {
			if ((len + 1) * 3 > data.length) {
				data = java.util.Arrays.copyOf(data, data.length * 2);
			}
			data[len * 3] = key;
			data[len * 3 + 1] = start;
			data[len * 3 + 2] = end;
			len++;
		}

		void truncate(int newLen) {
			len = newLen;
		}

		int key(int i) {
			return data[i * 3];
		}

		int start(int i) {
			return data[i * 3 + 1];
		}

		int end(int i) {
			return data[i * 3 + 2];
		}

		/** キーの位置を返す。なければ -1。 */
		int find(int key) {
			for (int i = 0; i < len; i++) {
				if (data[i * 3] == key) {
					return i;
				}
			}
			return -1;
		}
	}

	/** 試行中のキャプチャ。PatternMatcher はスレッドセーフでない（{@link #hi} と同じ）。 */
	private final CaptureStack caps = new CaptureStack();

	/**
	 * 再帰的なパターンマッチング。
	 *
	 * <p>
	 * パターンの {@code patIdx} 番目のトークンから、 トークン列の {@code tokIdx} 番目以降にマッチを試みる。
	 * </p>
	 *
	 * @param pattern
	 *            fromパターン
	 * @param patIdx
	 *            現在のパターンインデックス
	 * @param tokens
	 *            フラットトークンリスト
	 * @param tokIdx
	 *            現在のトークンインデックス
	 * @return マッチ成功時はマッチ終了インデックス (exclusive)、失敗時は -1
	 */
	private int matchRecursive(List<ConversionToken> pattern, int patIdx, List<String> tokens, int tokIdx) {

		// パターン末尾に達したら成功
		if (patIdx == pattern.size()) {
			return tokIdx;
		}
		// トークン末尾に達してパターンが残っていたら失敗
		if (tokIdx > tokens.size()) {
			return -1;
		}

		ConversionToken patToken = pattern.get(patIdx);

		if (patToken.isAbstractParam()) {
			// ABSTRACT_PARAM[nn]: 括弧深さを考慮したアンカー探索
			return matchAbstractParam(pattern, patIdx, patToken.getCaptureKey(), tokens, tokIdx);
		} else if (patToken.isAbstractTokenParam()) {
			// ABSTRACT_TOKEN[nn]: 現在位置の1トークンだけをキャプチャ
			return matchAbstractToken(pattern, patIdx, patToken.getCaptureKey(), tokens, tokIdx);
		} else if (patToken.isReceiverParam()) {
			// RECEIVER[nn]: postfix チェーンに限定したアンカー探索
			return matchReceiverParam(pattern, patIdx, patToken.getCaptureKey(), tokens, tokIdx);
		} else {
			// 具体トークン: 完全一致チェック
			touch(tokIdx);
			if (tokIdx >= tokens.size()) {
				return -1;
			}
			if (!tokens.get(tokIdx).equals(patToken.getValue())) {
				return -1;
			}
			return matchRecursive(pattern, patIdx + 1, tokens, tokIdx + 1);
		}
	}

	/**
	 * ABSTRACT_PARAM のマッチング処理（括弧深さ考慮版）。
	 *
	 * <p>
	 * パターンの次の具体トークン（アンカー）を、括弧深さが 0 の位置でのみ 候補として探索する。これにより:
	 * </p>
	 * <ul>
	 * <li>{@code sin(CreateMessage(a, b))} → ABSTRACT_PARAM が
	 * {@code CreateMessage(a, b)} 全体をキャプチャ</li>
	 * <li>{@code AfxMessageBox(expr, MB_OK)} → {@code ,} の前の {@code expr}
	 * 全体をキャプチャ</li>
	 * </ul>
	 *
	 * <p>
	 * 同じキャプチャキーが複数回登場した場合、 1回目のキャプチャ内容と一致する場合のみ成功とする（グループ参照）。
	 * </p>
	 *
	 * @param pattern
	 *            fromパターン
	 * @param patIdx
	 *            現在の ABSTRACT_PARAM のパターンインデックス
	 * @param captureKey
	 *            captures マップのキー
	 * @param tokens
	 *            フラットトークンリスト
	 * @param tokIdx
	 *            現在のトークンインデックス
	 * @return マッチ成功時はマッチ終了インデックス (exclusive)、失敗時は -1
	 */
	private int matchAbstractParam(List<ConversionToken> pattern, int patIdx, int captureKey, List<String> tokens,
			int tokIdx) {
		int groupRef = tryGroupReference(pattern, patIdx, captureKey, tokens, tokIdx);
		if (groupRef != NOT_CAPTURED)
			return groupRef;

		int nextConcretePatIdx = findNextConcretePatIdx(pattern, patIdx + 1);
		if (nextConcretePatIdx >= pattern.size()) {
			return searchWithoutAnchor(pattern, patIdx, captureKey, tokens, tokIdx,
					PatternMatcher::hasNoTopLevelComma);
		}
		return searchByAnchor(pattern, patIdx, captureKey, tokens, tokIdx,
				pattern.get(nextConcretePatIdx).getValue(), PatternMatcher::hasNoTopLevelComma);
	}

	/**
	 * ABSTRACT_TOKEN[nn] のマッチング処理（単一トークンキャプチャ）。
	 *
	 * <p>
	 * ABSTRACT_PARAM が括弧深度を考慮した任意長トークン列をキャプチャするのに対し、 ABSTRACT_TOKEN は
	 * 現在位置の <strong>1トークンだけ</strong> を確実に束縛する。これにより 変数名・型名等の「1トークンだけを取りたい」箇所で
	 * 貪欲キャプチャによる誤マッチを防ぐ。
	 * </p>
	 *
	 * <p>
	 * 同じキャプチャキーが複数回登場した場合、 1回目のキャプチャ内容（1トークン）と一致する場合のみ成功とする（グループ参照）。
	 * </p>
	 *
	 * @param pattern
	 *            fromパターン
	 * @param patIdx
	 *            現在の ABSTRACT_TOKEN のパターンインデックス
	 * @param captureKey
	 *            captures マップのキー
	 * @param tokens
	 *            フラットトークンリスト
	 * @param tokIdx
	 *            現在のトークンインデックス
	 * @return マッチ成功時はマッチ終了インデックス (exclusive)、失敗時は -1
	 */
	private int matchAbstractToken(List<ConversionToken> pattern, int patIdx, int captureKey, List<String> tokens,
			int tokIdx) {
		int groupRef = tryGroupReference(pattern, patIdx, captureKey, tokens, tokIdx);
		if (groupRef != NOT_CAPTURED)
			return groupRef;

		touch(tokIdx);
		if (tokIdx >= tokens.size()) {
			return -1;
		}
		int mark = caps.len;
		caps.push(captureKey, tokIdx, tokIdx + 1);
		int result = matchRecursive(pattern, patIdx + 1, tokens, tokIdx + 1);
		if (result >= 0) {
			return result;
		}
		caps.truncate(mark);
		return -1;
	}

	/**
	 * キャプチャ候補に深さ 0 のカンマが含まれないかチェックする。
	 *
	 * <p>
	 * これにより {@code from: f(ABSTRACT_PARAM00)} は引数1個の呼び出しにしかマッチしない。 ネスト式
	 * {@code g(a, b)} の中のカンマは depth > 0 なので影響しない。
	 * </p>
	 */
	private static boolean hasNoTopLevelComma(List<String> tokens) {
		BracketDepthTracker tracker = new BracketDepthTracker();
		for (String t : tokens) {
			tracker.track(t);
			if (tracker.atSurface() && ",".equals(t))
				return false;
		}
		return true;
	}

	/**
	 * RECEIVER[nn] のマッチング処理。
	 *
	 * <p>
	 * ABSTRACT_PARAM と同様のアンカー探索を行うが、キャプチャされたトークン列が 有効な postfix
	 * チェーン（識別子・メンバアクセス・添字・関数呼び出しの連鎖）で あることを追加で検証する。
	 * </p>
	 *
	 * <p>
	 * 有効な postfix チェーンの条件:
	 * </p>
	 * <ul>
	 * <li>空でないこと</li>
	 * <li>先頭が括弧でないこと</li>
	 * <li>深さ 0 のトークンが識別子・{@code .}・{@code ->} のみであること</li>
	 * <li>括弧が均衡していること</li>
	 * </ul>
	 *
	 * <p>
	 * 単一の合成置換トークン（変換後の中間表現）はそのまま有効と判定する。
	 * </p>
	 *
	 * @param pattern
	 *            fromパターン
	 * @param patIdx
	 *            現在の RECEIVER のパターンインデックス
	 * @param captureKey
	 *            captures マップのキー（RECEIVER_CAPTURE_KEY 固定 = 100）
	 * @param tokens
	 *            フラットトークンリスト
	 * @param tokIdx
	 *            現在のトークンインデックス
	 * @return マッチ成功時はマッチ終了インデックス (exclusive)、失敗時は -1
	 */
	private int matchReceiverParam(List<ConversionToken> pattern, int patIdx, int captureKey, List<String> tokens,
			int tokIdx) {
		// RECEIVER は "." や "->" の直後から始まれない。
		// これによりドットチェーン中間のメソッド名が誤ってレシーバーとして捕捉されることを防ぐ。
		if (tokIdx > 0 && isDotOrArrow(tokens.get(tokIdx - 1)))
			return -1;

		int groupRef = tryGroupReference(pattern, patIdx, captureKey, tokens, tokIdx);
		if (groupRef != NOT_CAPTURED)
			return groupRef;

		Predicate<List<String>> receiverFilter;
		if (diagnosticMode) {
			receiverFilter = ReceiverCapturePolicy::passesPrefilterForDiagnostic;
		} else if (receiverValidator == null) {
			receiverFilter = ReceiverCapturePolicy::passesPrefilterForDiagnostic;
		} else {
			final ReceiverValidator v = receiverValidator;
			receiverFilter = captured -> {
				if (captured.size() == 1)
					return true;
				if (!ReceiverCapturePolicy.passesPrefilter(captured))
					return false;
				return v.isValid(captured);
			};
		}
		int nextConcretePatIdx = findNextConcretePatIdx(pattern, patIdx + 1);
		if (nextConcretePatIdx >= pattern.size()) {
			return searchWithoutAnchor(pattern, patIdx, captureKey, tokens, tokIdx, receiverFilter);
		}
		return searchByAnchor(pattern, patIdx, captureKey, tokens, tokIdx,
				pattern.get(nextConcretePatIdx).getValue(), receiverFilter);
	}

	/**
	 * トークンが "." または "->" かどうかを返す。
	 */
	private static boolean isDotOrArrow(String token) {
		return ".".equals(token) || "->".equals(token);
	}

	// =========================================================================
	// A1: near-miss 検出
	// なぜ追加したか: ルールが「あと1トークンだけ違う」場合の情報をレポートに出すことで
	// ルール修正コストを大幅に下げるため。通常変換パスには影響しない。
	// =========================================================================

	/**
	 * A1 ニアミス検出用: 指定開始位置からパターンのマッチを試み、 何番目のパターントークンまで一致できたか（深さ）を返す。
	 *
	 * <p>
	 * マッチ成功時は {@code pattern.size()} を返す。 失敗時は失敗したパターンインデックスを返す（0 = 先頭トークン不一致）。
	 * </p>
	 *
	 * <p>
	 * 抽象トークン（ABSTRACT_PARAM / RECEIVER）は、次の具体アンカーを探して
	 * 深さをカウントする簡易実装。通常マッチ（{@link #tryMatch}）より粗いが ルール修正の手掛かりとしては十分な精度を持つ。
	 * </p>
	 *
	 * @param rule
	 *            変換ルール
	 * @param tokens
	 *            フラットトークンリスト
	 * @param startIdx
	 *            マッチ開始インデックス
	 * @return マッチ深さ（0 〜 {@code pattern.size()}）
	 */
	public int tryMatchGetDepth(ConversionRule rule, List<String> tokens, int startIdx) {
		List<ConversionToken> pattern = rule.getFromTokens();
		if (pattern.isEmpty() || startIdx >= tokens.size()) {
			return 0;
		}
		return matchDepthSimple(pattern, 0, tokens, startIdx);
	}

	/**
	 * パターンを先頭から順に照合し、到達した最大パターンインデックスを返す（簡易版）。
	 *
	 * <p>
	 * 抽象トークンに遭遇した場合は次の具体アンカーを探し、 アンカーが見つかれば深さをインクリメントして継続する。
	 * </p>
	 */
	private int matchDepthSimple(List<ConversionToken> pattern, int patIdx, List<String> tokens, int tokIdx) {
		if (patIdx >= pattern.size()) {
			return pattern.size(); // 成功
		}
		if (tokIdx >= tokens.size()) {
			return patIdx;
		}

		ConversionToken pat = pattern.get(patIdx);

		if (!pat.isAbstractParam() && !pat.isAbstractTokenParam() && !pat.isReceiverParam()) {
			// 具体トークン: 完全一致チェック
			if (tokens.get(tokIdx).equals(pat.getValue())) {
				return matchDepthSimple(pattern, patIdx + 1, tokens, tokIdx + 1);
			} else {
				return patIdx;
			}
		} else {
			// 抽象トークン: 次の具体アンカーを探して先に進む
			int nextConcretePatIdx = findNextConcretePatIdx(pattern, patIdx + 1);
			if (nextConcretePatIdx >= pattern.size()) {
				// 残りパターンが全て抽象トークン → 到達扱いで success
				return pattern.size();
			}
			String anchor = pattern.get(nextConcretePatIdx).getValue();
			BracketDepthTracker tracker = new BracketDepthTracker();
			for (int i = tokIdx; i < tokens.size(); i++) {
				if (tracker.atSurface() && tokens.get(i).equals(anchor)) {
					// アンカー発見: patIdx+1 から再帰
					return matchDepthSimple(pattern, patIdx + 1, tokens, i);
				}
				tracker.track(tokens.get(i));
			}
			// アンカーが見つからない → 深さ patIdx まで到達
			return patIdx;
		}
	}

	/**
	 * ニアミス検出用に、トークン列を整数 ID の配列へ置き換えたもの。
	 *
	 * <p>
	 * <strong>なぜ追加したか</strong>: ニアミス検出は「ルール数 × 全開始位置」で {@link #tryMatchGetDepth} を呼び、
	 * 抽象トークン始まりのルールではアンカーが見つかるまで（なければ末尾まで）走査する。大きな関数では変換後の処理時間の
	 * 大半をここが占めていた。同じ文字列に同じ ID を振っておけば、比較は整数の比較で済み、括弧の判定も前計算できる
	 * （Rust 版がトークンを u32 に interning しているのと同じ）。走査の仕方と結果は {@link #tryMatchGetDepth} と同じ。
	 * </p>
	 */
	public static final class InternedTokens {
		private static final byte OTHER = 0;
		private static final byte OPEN = 1;
		private static final byte CLOSE = 2;
		/** パターン中の抽象トークン（ABSTRACT_PARAM / ABSTRACT_TOKEN / RECEIVER）。 */
		private static final int ABSTRACT = -2;
		/** トークン列に現れない具体トークン（どのトークンとも一致しない）。 */
		private static final int ABSENT = -1;

		private final int[] ids;
		private final byte[] brackets;
		private final Map<String, Integer> table = new HashMap<>();
		private final IdentityHashMap<ConversionRule, int[]> patterns = new IdentityHashMap<>();

		public InternedTokens(List<String> tokens) {
			ids = new int[tokens.size()];
			brackets = new byte[tokens.size()];
			for (int i = 0; i < ids.length; i++) {
				String t = tokens.get(i);
				ids[i] = table.computeIfAbsent(t, k -> table.size());
				brackets[i] = BracketTokens.isOpen(t) ? OPEN : BracketTokens.isClose(t) ? CLOSE : OTHER;
			}
		}

		public int size() {
			return ids.length;
		}

		private int[] pattern(ConversionRule rule) {
			return patterns.computeIfAbsent(rule, r -> {
				List<ConversionToken> from = r.getFromTokens();
				int[] p = new int[from.size()];
				for (int i = 0; i < p.length; i++) {
					ConversionToken t = from.get(i);
					p[i] = t.isAbstractParam() || t.isAbstractTokenParam() || t.isReceiverParam() ? ABSTRACT
							: table.getOrDefault(t.getValue(), ABSENT);
				}
				return p;
			});
		}
	}

	/**
	 * {@link #tryMatchGetDepth(ConversionRule, List, int)} の整数 ID 版。結果は同じ。
	 */
	public int tryMatchGetDepth(ConversionRule rule, InternedTokens tokens, int startIdx) {
		if (rule.getFromTokens().isEmpty() || startIdx >= tokens.size()) {
			return 0;
		}
		return matchDepthInterned(tokens.pattern(rule), 0, tokens, startIdx);
	}

	/** {@link #matchDepthSimple} と同じ手順を整数 ID で行う。 */
	private static int matchDepthInterned(int[] pattern, int patIdx, InternedTokens toks, int tokIdx) {
		if (patIdx >= pattern.length) {
			return pattern.length;
		}
		int[] ids = toks.ids;
		if (tokIdx >= ids.length) {
			return patIdx;
		}
		int pat = pattern[patIdx];
		if (pat != InternedTokens.ABSTRACT) {
			return ids[tokIdx] == pat ? matchDepthInterned(pattern, patIdx + 1, toks, tokIdx + 1) : patIdx;
		}
		int next = patIdx + 1;
		while (next < pattern.length && pattern[next] == InternedTokens.ABSTRACT) {
			next++;
		}
		if (next >= pattern.length) {
			return pattern.length;
		}
		int anchor = pattern[next];
		byte[] brackets = toks.brackets;
		int depth = 0;
		for (int i = tokIdx; i < ids.length; i++) {
			if (depth == 0 && ids[i] == anchor) {
				return matchDepthInterned(pattern, patIdx + 1, toks, i);
			}
			// BracketDepthTracker.track と同じ（深さ 0 での閉じ括弧は無視）
			if (brackets[i] == InternedTokens.OPEN) {
				depth++;
			} else if (brackets[i] == InternedTokens.CLOSE && depth > 0) {
				depth--;
			}
		}
		return patIdx;
	}

	/**
	 * パターンの {@code fromPatIdx} 以降で最初の具体トークン（抽象化トークンでない）のインデックスを返す。 見つからなければ
	 * {@code pattern.size()} を返す。
	 */
	private static int findNextConcretePatIdx(List<ConversionToken> pattern, int fromPatIdx) {
		int idx = fromPatIdx;
		while (idx < pattern.size() && (pattern.get(idx).isAbstractParam() || pattern.get(idx).isAbstractTokenParam()
				|| pattern.get(idx).isReceiverParam())) {
			idx++;
		}
		return idx;
	}

	/**
	 * グループ参照チェック。
	 *
	 * <p>
	 * 同じキャプチャキーが既にキャプチャ済みの場合、その内容と一致するかを検証する。
	 * </p>
	 *
	 * @return {@link #NOT_CAPTURED} = 未キャプチャ（探索続行）、 {@code -1} = ミスマッチ、{@code n>=0} = 成功（終了インデックス）
	 */
	private int tryGroupReference(List<ConversionToken> pattern, int patIdx, int captureKey, List<String> tokens,
			int tokIdx) {
		int c = caps.find(captureKey);
		if (c < 0)
			return NOT_CAPTURED;
		int expStart = caps.start(c);
		int size = caps.end(c) - expStart;
		int end = tokIdx + size;
		touch(Math.min(end, tokens.size()));
		if (end > tokens.size())
			return -1;
		// キャプチャ済みの範囲と同じトークン列が続くか（トークン列は試行中に変わらない）
		for (int k = 0; k < size; k++) {
			if (!tokens.get(tokIdx + k).equals(tokens.get(expStart + k)))
				return -1;
		}
		return matchRecursive(pattern, patIdx + 1, tokens, end);
	}

	/**
	 * アンカーなしのバックトラック探索。 パターン末尾まで全部抽象化トークンの場合に使用する。 {@code captureFilter} に
	 * {@code c -> true} を渡すと ABSTRACT_PARAM 版と等価。
	 */
	private int searchWithoutAnchor(List<ConversionToken> pattern, int patIdx, int captureKey, List<String> tokens,
			int tokIdx, Predicate<List<String>> captureFilter) {
		for (int captureEnd = tokIdx; captureEnd <= tokens.size(); captureEnd++) {
			touch(captureEnd);
			// フィルタは読むだけなのでコピーせずビューを渡す
			if (!captureFilter.test(tokens.subList(tokIdx, captureEnd)))
				continue;
			int mark = caps.len;
			caps.push(captureKey, tokIdx, captureEnd);
			int result = matchRecursive(pattern, patIdx + 1, tokens, captureEnd);
			if (result >= 0) {
				return result;
			}
			caps.truncate(mark);
		}
		return -1;
	}

	/**
	 * 括弧深さ対応のアンカー探索ループ。 深さ 0 でアンカートークンを見つけたときのみキャプチャを試みる。 {@code captureFilter} に
	 * {@code c -> true} を渡すと ABSTRACT_PARAM 版と等価。
	 *
	 * <p>
	 * <strong>早期終了</strong>: depth 0 で {@code ;} または
	 * {@code {}（ブロック開始）に達した場合は探索を打ち切る。 RECEIVER/ABSTRACT_PARAM のキャプチャは文境界を跨げないため、
	 * 余分な線形走査を省いて O(T²) → O(T×K) に改善する。
	 * </p>
	 */
	private int searchByAnchor(List<ConversionToken> pattern, int patIdx, int captureKey, List<String> tokens,
			int tokIdx, String anchorValue,
			Predicate<List<String>> captureFilter) {
		BracketDepthTracker tracker = new BracketDepthTracker();
		for (int i = tokIdx; i < tokens.size(); i++) {
			touch(i);
			String t = tokens.get(i);
			if (tracker.atSurface() && t.equals(anchorValue)) {
				// フィルタは読むだけなのでコピーせずビューを渡す
				if (captureFilter.test(tokens.subList(tokIdx, i))) {
					int mark = caps.len;
					caps.push(captureKey, tokIdx, i);
					int result = matchRecursive(pattern, patIdx + 1, tokens, i);
					if (result >= 0) {
						return result;
					}
					caps.truncate(mark);
				}
			}
			// depth 0 で文境界（;）またはブロック開始（{）に達したら探索終了。
			// RECEIVER/ABSTRACT_PARAM は `;` を跨げない（ReceiverCapturePolicy が depth 0 の `;`
			// を拒否）。`{` 到達時も既存ルールでは跨ぎが不要なため早期終了で正確性が保たれる。
			// 打ち切り時は読んだのが i までなので、末尾まで読んだ扱い（下の touch）にしないよう直接返す
			if (tracker.atSurface() && (";".equals(t) || "{".equals(t))) {
				return -1;
			}
			if (!tracker.track(t) && !t.equals(anchorValue)) {
				return -1;
			}
		}
		// 末尾まで探索した: 後ろにトークンが増えれば結果が変わりうる
		touch(tokens.size());
		return -1;
	}

}
