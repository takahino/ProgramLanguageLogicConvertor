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

package io.github.takahino.cpp2csharp.transform;

import io.github.takahino.cpp2csharp.matcher.MatchResult;
import io.github.takahino.cpp2csharp.matcher.PatternMatcher;
import io.github.takahino.cpp2csharp.matcher.ReceiverValidator;
import io.github.takahino.cpp2csharp.rule.ConversionRule;
import io.github.takahino.cpp2csharp.rule.ConversionToken;
import io.github.takahino.cpp2csharp.transform.strategy.MatchSelectionContext;
import io.github.takahino.cpp2csharp.transform.strategy.MatchSelectionInput;
import io.github.takahino.cpp2csharp.transform.strategy.MatchSelectionStrategy;
import io.github.takahino.cpp2csharp.transform.strategy.RightmostFirstSelectionStrategy;
import io.github.takahino.cpp2csharp.transform.strategy.SelectionDecision;
import io.github.takahino.cpp2csharp.tree.AstNode;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * フラットなトークンリストにパターンマッチ変換を繰り返し適用して C# コードを生成するクラス。
 *
 * <h2>変換フロー（フラットトークンリスト方式）</h2>
 * <ol>
 * <li>呼び出し元から受け取った初期トークンノード列を使用</li>
 * <li>全変換ルールに対してパターンマッチングを実施</li>
 * <li><strong>右端優先・最短範囲優先</strong>で変換を適用</li>
 * <li>マッチしたトークン範囲を置換テキストで差し替え（リスト Splice）</li>
 * <li>変化がなくなるまで繰り返す（最大 50,000 パス）</li>
 * </ol>
 *
 * <h2>右端優先処理の意義</h2>
 * <p>
 * {@code sqrt(pow(x, 2.0) + pow(y, 2.0))} のようなネスト式では、 最右端（最内側）の {@code pow}
 * を先に変換し、その後 {@code sqrt} を変換することで 正しく
 * {@code Math.Sqrt(Math.Pow(x, 2.0) + Math.Pow(y, 2.0))} が得られる。
 * </p>
 *
 * <h2>曖昧性解消（特異性優先）</h2>
 * <p>
 * 同一位置・同一範囲に複数ルールがマッチした場合、 <strong>具体トークン数が最大のルール（最も特異的）</strong>を優先する。
 * 特異性が同じ場合のみ「真の曖昧マッチ」としてエラーを記録し変換しない。
 * </p>
 *
 * <h2>スレッド安全性</h2>
 * <p>
 * 本クラスはスレッドセーフではない。{@code errors}, {@code appliedTransforms},
 * {@code diagnosticCandidates} はインスタンスフィールドであり、同一インスタンスを複数スレッドから同時に
 * {@code transformWithPhases} で 呼ぶとデータが混在する。マルチスレッド化する場合は、変換対象ファイルごとに
 * {@link io.github.takahino.cpp2csharp.converter.CppToCSharpConverter} を new
 * し、converter を共有しないこと。
 * </p>
 */
public class Transformer {

	private static final Logger LOGGER = LoggerFactory.getLogger(Transformer.class);

	/** 最大変換パス数（無限ループ防止）のデフォルト値 */
	private static final int DEFAULT_MAX_PASSES = 50000;

	/** 最大変換パス数（テスト用に指定可能） */
	public static final int DEFAULT_MAX_PASSES_CONST = 50000;

	/** 最大変換パス数（テスト用に指定可能） */
	private final int maxPasses;

	/**
	 * 差分再マッチを使うか（既定 true）。{@code -Dcpp2csharp.incremental=false} で従来の全件再マッチに戻す。
	 * 結果は同じで、速度比較と検証のために切り替えられるようにしている。
	 */
	private static final boolean INCREMENTAL = Boolean
			.parseBoolean(System.getProperty("cpp2csharp.incremental", "true"));

	/** 開始位置 1 つ分のマッチ結果と、その試行が読んだトークンの最大位置。 */
	private static final class StartCache {
		List<MatchResult> matches = List.of();
		int hi;
	}

	/** ユニットごとに作る PatternMatcher へ渡すため保持する（null 可）。 */
	private final ReceiverValidator receiverValidator;
	private final PatternMatcher patternMatcher;
	private final MatchSelectionStrategy selectionStrategy;

	/** 変換エラー情報を記録するリスト */
	private final List<TransformError> errors = new ArrayList<>();

	/** 適用した変換のログ（時系列、レポート出力用） */
	private final List<AppliedTransform> appliedTransforms = new ArrayList<>();

	/** 診断候補（フィルタ無視再マッチで検出した要確認候補） */
	private final List<DiagnosticCandidate> diagnosticCandidates = new ArrayList<>();

	/** MAIN フェーズ各フェーズ完了時のコードスナップショット（phases.html 用） */
	private final List<String> mainPhaseSnapshots = new ArrayList<>();

	/**
	 * 変換ステップ通し番号（ユニット間を通じて連番になるようインスタンス変数で管理）。 {@link #prepareForNewConversion}
	 * でリセットする。
	 */
	private int sequence = 0;

	/**
	 * コンストラクタ。デフォルトの最大パス数（50,000）と RightmostFirstSelectionStrategy で初期化する。
	 */
	public Transformer() {
		this(DEFAULT_MAX_PASSES);
	}

	/**
	 * コンストラクタ（テスト用）。最大パス数を指定可能。
	 *
	 * @param maxPasses
	 *            フェーズあたりの最大変換パス数
	 */
	public Transformer(int maxPasses) {
		this(maxPasses, new RightmostFirstSelectionStrategy());
	}

	/**
	 * コンストラクタ。最大パス数とマッチ選択戦略を指定可能。
	 *
	 * @param maxPasses
	 *            フェーズあたりの最大変換パス数
	 * @param selectionStrategy
	 *            マッチ選択戦略（差し替え可能）
	 */
	public Transformer(int maxPasses, MatchSelectionStrategy selectionStrategy) {
		this(maxPasses, selectionStrategy, null);
	}

	/**
	 * コンストラクタ。最大パス数、マッチ選択戦略、ReceiverValidator を指定可能。
	 *
	 * @param maxPasses
	 *            フェーズあたりの最大変換パス数
	 * @param selectionStrategy
	 *            マッチ選択戦略（差し替え可能）
	 * @param receiverValidator
	 *            RECEIVER キャプチャの妥当性検証器（null の場合はプリフィルタのみ使用）
	 */
	public Transformer(int maxPasses, MatchSelectionStrategy selectionStrategy, ReceiverValidator receiverValidator) {
		this.maxPasses = maxPasses;
		this.receiverValidator = receiverValidator;
		this.patternMatcher = new PatternMatcher(receiverValidator);
		this.selectionStrategy = selectionStrategy;
	}

	/**
	 * トークンノード列全体に変換ルールを適用し、C# コードを生成する。 コメントは保持しない（後方互換）。
	 *
	 * @param initialTokenNodes
	 *            初期トークンノード列
	 * @param rules
	 *            適用する変換ルールリスト
	 * @return 変換後の C# コード文字列
	 */
	public String transform(List<AstNode> initialTokenNodes, List<ConversionRule> rules) {
		return transform(initialTokenNodes, rules, Map.of());
	}

	/**
	 * トークンノード列全体に変換ルールを適用し、C# コードを生成する。 変換されなかったトークンに付随するコメントを出力に保持する。
	 *
	 * @param initialTokenNodes
	 *            初期トークンノード列
	 * @param rules
	 *            適用する変換ルールリスト
	 * @param commentsBeforeToken
	 *            ストリームインデックス → そのトークン直前のコメントリスト
	 * @return 変換後の C# コード文字列
	 */
	public String transform(List<AstNode> initialTokenNodes, List<ConversionRule> rules,
			Map<Integer, List<String>> commentsBeforeToken) {
		return transformWithPhases(initialTokenNodes, List.of(rules), commentsBeforeToken);
	}

	/**
	 * トークンノード列全体にフェーズ別変換ルールを適用し、C# コードを生成する。 各フェーズのルールを順に適用し、フェーズ内ではマッチがなくなるまで反復する。
	 * フェーズをまたぐ適用順を保証する（例: [01]_ブロックコメント → [02]_標準置き換え）。
	 *
	 * <p>
	 * 変換ループはフラットな {@code List<AstNode>} を直接 Splice（subList 置き換え）して管理する。
	 * </p>
	 *
	 * @param initialTokenNodes
	 *            初期トークンノード列
	 * @param rulesByPhase
	 *            フェーズごとのルールリスト（適用順）
	 * @param commentsBeforeToken
	 *            ストリームインデックス → そのトークン直前のコメントリスト
	 * @return 変換後の C# コード文字列
	 */
	public String transformWithPhases(List<AstNode> initialTokenNodes, List<List<ConversionRule>> rulesByPhase,
			Map<Integer, List<String>> commentsBeforeToken) {
		List<AstNode> nodes = transformWithPhasesReturnNodes(initialTokenNodes, rulesByPhase, commentsBeforeToken);
		return buildOutput(nodes, commentsBeforeToken);
	}

	/**
	 * トークンノード列全体にフェーズ別変換ルールを適用し、変換後のトークンノード列を返す。
	 *
	 * <p>
	 * {@link #transformWithPhases} と同じ変換ロジックだが、文字列ではなく {@link AstNode}
	 * のリストを返す。3パス構成（pre/main/post フェーズ）で、 フェーズ間に再トークン化が必要な場合に使用する。
	 * </p>
	 *
	 * @param initialTokenNodes
	 *            初期トークンノード列
	 * @param rulesByPhase
	 *            フェーズごとのルールリスト（適用順）
	 * @param commentsBeforeToken
	 *            ストリームインデックス → そのトークン直前のコメントリスト
	 * @return 変換後のトークンノード列
	 */
	public List<AstNode> transformWithPhasesReturnNodes(List<AstNode> initialTokenNodes,
			List<List<ConversionRule>> rulesByPhase, Map<Integer, List<String>> commentsBeforeToken) {
		prepareForNewConversion();
		List<AstNode> result = processUnitReturnNodes(initialTokenNodes, rulesByPhase, commentsBeforeToken);
		runPostTransformScans(result, rulesByPhase);
		return result;
	}

	/**
	 * 変換セッションを初期化する。
	 *
	 * <p>
	 * ユニットごとの変換ループを始める前に 1 回だけ呼ぶこと。複数ユニットを処理する場合は、このメソッドを 1 回呼んだ後に
	 * {@link #processUnitReturnNodes} を各ユニットに対して呼ぶ。
	 * </p>
	 */
	public void prepareForNewConversion() {
		errors.clear();
		appliedTransforms.clear();
		diagnosticCandidates.clear();
		mainPhaseSnapshots.clear();
		sequence = 0;
	}

	/**
	 * 1 つの処理単位に対して変換フェーズを実行し、変換後トークン列を返す。
	 *
	 * <p>
	 * state（errors / appliedTransforms 等）をクリアしない。 複数ユニットを連続で処理する場合は state が累積される。
	 * 呼び出し前に {@link #prepareForNewConversion} を 1 回だけ呼ぶこと。
	 * </p>
	 *
	 * <p>
	 * 可視化ファイルが {@link #prepareForNewConversion} で生成されている場合、
	 * 各ユニットの変換ステップを追記する（ユニット間で連番が続く）。
	 * </p>
	 *
	 * @param initialTokenNodes
	 *            処理対象のトークンノード列（1 ユニット分）
	 * @param rulesByPhase
	 *            フェーズごとのルールリスト
	 * @param commentsBeforeToken
	 *            コメントマップ
	 * @return 変換後のトークンノード列
	 */
	public List<AstNode> processUnitReturnNodes(List<AstNode> initialTokenNodes,
			List<List<ConversionRule>> rulesByPhase, Map<Integer, List<String>> commentsBeforeToken) {
		UnitOutcome outcome = processUnitIsolated(initialTokenNodes, rulesByPhase, commentsBeforeToken);
		mergeUnitOutcome(outcome);
		return outcome.nodes();
	}

	/**
	 * 1 ユニット分の変換結果。{@code applied} の sequence はユニット内の連番（1 始まり）で、
	 * {@link #mergeUnitOutcome} が全体の連番に振り直す。
	 */
	public record UnitOutcome(List<AstNode> nodes, List<TransformError> errors, List<AppliedTransform> applied,
			List<String> snapshots) {
	}

	/**
	 * ユニットの結果を、処理した順に Transformer の状態（errors / appliedTransforms / スナップショット）へ加える。
	 *
	 * <p>
	 * ユニットを並列に変換しても、この呼び出しを元のユニット順に行えば、順に処理した場合と同じ状態になる。
	 * </p>
	 */
	public void mergeUnitOutcome(UnitOutcome outcome) {
		for (AppliedTransform a : outcome.applied()) {
			sequence++;
			appliedTransforms.add(a.withSequence(sequence));
		}
		errors.addAll(outcome.errors());
		mainPhaseSnapshots.addAll(outcome.snapshots());
	}

	/**
	 * 1 ユニットを変換し、結果をユニット内に閉じて返す（Transformer の状態は変えない）。
	 *
	 * <p>
	 * <strong>なぜ分けたか</strong>: 関数ユニットどうしは独立しているので並列に変換できる（Rust 版と同じ）。
	 * 状態を持つ {@link PatternMatcher}（差分再マッチ用の hi、試行中のキャプチャ、索引キャッシュ）は呼び出しごとに作り、
	 * 曖昧マッチなどのエラーもユニット内のリストに記録する。共有するのは読み取り専用のルール・コメントマップと、
	 * スレッドセーフな選択戦略・ReceiverValidator だけ。結果は {@link #mergeUnitOutcome} で元の順に合わせる。
	 * </p>
	 */
	public UnitOutcome processUnitIsolated(List<AstNode> initialTokenNodes, List<List<ConversionRule>> rulesByPhase,
			Map<Integer, List<String>> commentsBeforeToken) {
		List<AstNode> tokenNodes = new ArrayList<>(initialTokenNodes);
		PatternMatcher matcher = new PatternMatcher(receiverValidator);
		List<TransformError> unitErrors = new ArrayList<>();
		List<AppliedTransform> unitApplied = new ArrayList<>();
		List<String> unitSnapshots = new ArrayList<>();
		int unitSequence = 0;

		for (int phaseIndex = 0; phaseIndex < rulesByPhase.size(); phaseIndex++) {
			List<ConversionRule> phaseRules = rulesByPhase.get(phaseIndex);
			if (phaseRules.isEmpty()) {
				continue;
			}

			MatchSelectionContext selectionContext = createSelectionContext(unitErrors);
			boolean exitedNormally = false;
			// トークン文字列（splice に合わせてその場で更新し、毎パス作り直さない）
			ArrayList<String> liveTokens = new ArrayList<>(tokenNodes.size());
			for (AstNode n : tokenNodes) {
				liveTokens.add(n.getText());
			}
			// 行番号が単調なら buildLineContent は二分探索で行の範囲だけを見る。splice は単調性を崩さない
			// （置換ノードは置換範囲の先頭トークンの行を引き継ぐ）ので、フェーズの最初に 1 回だけ確かめればよい
			boolean linesMonotone = isLineMonotone(tokenNodes);
			// 差分再マッチ用: 開始位置ごとのキャッシュと、再マッチする開始位置
			ArrayList<StartCache> cache = null;
			int[] dirty = null;
			int lastMatchCount = 0;
			if (INCREMENTAL) {
				cache = new ArrayList<>(tokenNodes.size());
				for (int s = 0; s < tokenNodes.size(); s++) {
					cache.add(new StartCache());
				}
				dirty = new int[liveTokens.size()];
				for (int s = 0; s < dirty.length; s++) {
					dirty[s] = s;
				}
			}
			for (int pass = 0; pass < maxPasses; pass++) {
				List<String> tokens = liveTokens;
				List<MatchResult> allMatches;
				if (INCREMENTAL) {
					for (int s : dirty) {
						StartCache c = new StartCache();
						List<MatchResult> found = new ArrayList<>(1);
						c.hi = matcher.matchAt(phaseRules, tokens, s, found);
						c.matches = found.isEmpty() ? List.of() : found;
						cache.set(s, c);
					}
					// 開始位置順・位置内はルール試行順に並べる（matchAll と同じ順序）。
					// 件数はパスごとにほとんど変わらないので、前回の件数で容量を確保して拡張コピーを避ける
					ArrayList<MatchResult> flat = new ArrayList<>(lastMatchCount + 8);
					for (StartCache c : cache) {
						if (!c.matches.isEmpty()) {
							flat.addAll(c.matches);
						}
					}
					lastMatchCount = flat.size();
					allMatches = flat;
				} else {
					allMatches = matcher.matchAll(phaseRules, tokens);
				}
				if (allMatches.isEmpty()) {
					exitedNormally = true;
					break;
				}

				MatchSelectionInput selectionInput = new MatchSelectionInput(allMatches, tokens, selectionContext);
				SelectionDecision decision = selectionStrategy.selectBest(selectionInput);
				if (!decision.hasMatch()) {
					exitedNormally = true;
					break;
				}

				MatchResult best = decision.match();
				unitSequence++;
				String matchedNode = String.join(" ", tokens.subList(best.getStartIndex(), best.getEndIndex()));
				String transformedTo = best.getExpandedToTemplate();
				String ruleFrom = best.getRule().getFromTokens().stream().map(t -> t.getValue())
						.collect(Collectors.joining(" "));
				int sourceLine = 0;
				String lineBefore = "";
				String lineAfter = "";
				if (best.getStartIndex() < tokenNodes.size()) {
					sourceLine = tokenNodes.get(best.getStartIndex()).getLine();
					if (sourceLine > 0) {
						lineBefore = buildLineContent(tokenNodes, linesMonotone, sourceLine, -1, -1, null);
						lineAfter = buildLineContent(tokenNodes, linesMonotone, sourceLine, best.getStartIndex(),
								best.getEndIndex(), transformedTo);
					}
				}
				String strategyLabel = decision.fallbackUsed()
						? decision.selectedStrategy() + ":fallback_from_" + decision.fallbackFromStrategy()
						: decision.selectedStrategy();
				int startIdx = best.getStartIndex();
				int endIdx = best.getEndIndex();
				List<Integer> mergedIdsList = tokenNodes.subList(startIdx, endIdx).stream().map(AstNode::getId)
						.toList();
				unitApplied.add(new AppliedTransform(unitSequence, phaseIndex, best.getRule().getSourceFile(),
						ruleFrom, best.getRule().getToTemplate(), matchedNode, transformedTo, sourceLine, lineBefore,
						lineAfter, decision.selectedStrategy(), decision.fallbackFromStrategy(),
						decision.reasonSummary(), decision.selectionDetails(), startIdx, endIdx, mergedIdsList));

				int newCount = transformedTo != null && !transformedTo.isEmpty() ? 1 : 0;
				int oldLen = liveTokens.size();
				spliceInPlace(tokenNodes, startIdx, endIdx, transformedTo);
				liveTokens.subList(startIdx, endIdx).clear();
				if (newCount == 1) {
					liveTokens.add(startIdx, transformedTo);
				}
				if (INCREMENTAL) {
					dirty = updateCache(cache, startIdx, endIdx, newCount, oldLen);
				}

				LOGGER.info(String.format("変換適用 [フェーズ%d][%s]: [%s] → [%s]", phaseIndex + 1, strategyLabel, matchedNode,
						best.getRule().getToTemplate()));
				if (decision.selectionDetails() != null && !decision.selectionDetails().isEmpty()) {
					for (String line : decision.selectionDetails().split("\n")) {
						LOGGER.info("  " + line);
					}
				}
			}

			if (!exitedNormally) {
				List<MatchResult> remainingMatches = matcher.matchAll(phaseRules, liveTokens);
				if (!remainingMatches.isEmpty()) {
					String msg = String.format("パス上限 (%d) に到達しました。%d 件のマッチが未変換です。", maxPasses, remainingMatches.size());
					unitErrors.add(new TransformError(TransformError.ErrorType.PASS_LIMIT_REACHED, msg, remainingMatches));
					LOGGER.error(msg);
				}
			}
			unitSnapshots.add(buildOutput(tokenNodes, commentsBeforeToken));
		}

		return new UnitOutcome(tokenNodes, unitErrors, unitApplied, unitSnapshots);
	}

	/**
	 * 全ユニットの変換完了後に診断スキャンとニアミススキャンを実行する。
	 *
	 * <p>
	 * 引数 {@code finalNodes} は全ユニットの変換結果を結合したトークン列、 {@code allPhases}
	 * は絞り込み前の全ルールセット（絞り込みによる漏れを検出するため）。
	 * </p>
	 *
	 * @param finalNodes
	 *            変換完了後の全トークン列（ユニット結合済み）
	 * @param allPhases
	 *            全フェーズのルールリスト（未絞り込み）
	 */
	public void runPostTransformScans(List<AstNode> finalNodes, List<List<ConversionRule>> allPhases) {
		List<String> tokens = finalNodes.stream().map(AstNode::getText).toList();
		runDiagnosticScan(finalNodes, allPhases, tokens);
		runNearMissScan(finalNodes, allPhases, tokens);
	}

	/**
	 * MAIN フェーズ各フェーズ完了時のコードスナップショットを返す（phases.html 用）。
	 *
	 * @return フェーズ番号順のコードスナップショットリスト
	 */
	public List<String> getMainPhaseSnapshots() {
		return List.copyOf(mainPhaseSnapshots);
	}

	/**
	 * 全フェーズ完了後に、フィルタ無視で全ルールを再マッチし、診断候補を収集する。 変換は行わず、レポート用データのみ記録する。
	 */
	private void runDiagnosticScan(List<AstNode> tokenNodes, List<List<ConversionRule>> rulesByPhase,
			List<String> tokens) {
		List<ConversionRule> allRules = rulesByPhase.stream().flatMap(List::stream).toList();
		if (allRules.isEmpty()) {
			return;
		}
		List<MatchResult> matches = patternMatcher.matchAllForDiagnostic(allRules, tokens);
		boolean linesMonotone = isLineMonotone(tokenNodes);
		Set<String> seen = new LinkedHashSet<>();
		for (MatchResult m : matches) {
			int start = m.getStartIndex();
			int end = m.getEndIndex();
			if (start >= tokenNodes.size()) {
				continue;
			}
			int lineNumber = tokenNodes.get(start).getLine();
			String ruleSource = m.getRule().getSourceFile();
			String ruleFrom = m.getRule().getFromTokens().stream().map(t -> t.getValue())
					.collect(Collectors.joining(" "));
			String expandedTo = m.getExpandedToTemplate();
			String matchedText = String.join(" ", tokens.subList(start, Math.min(end, tokens.size())));
			String lineContent = lineNumber > 0 ? buildLineContent(tokenNodes, linesMonotone, lineNumber, -1, -1, null)
					: "";
			String dedupKey = lineNumber + "|" + start + "|" + end + "|" + ruleSource + "|" + ruleFrom;
			if (seen.contains(dedupKey)) {
				continue;
			}
			seen.add(dedupKey);
			diagnosticCandidates.add(new DiagnosticCandidate(lineNumber, ruleSource, ruleFrom, expandedTo, matchedText,
					lineContent, "still_matchable_after_all_phases"));
		}
	}

	/**
	 * A1 ニアミス候補収集: 全フェーズ完了後に、あと1トークンで一致するルールを収集する。
	 *
	 * <p>
	 * <strong>なぜ追加したか</strong>: ルールを書いたが期待どおりに発火しない場合、
	 * 「パターンのどの位置で不一致だったか」が分かれば修正コストが大幅に下がる。
	 * 通常変換パスへの影響を避けるため、{@link #runDiagnosticScan} 後に呼ぶ。
	 * パターン末尾1トークン手前まで一致したルール・位置をニアミス候補として記録する。
	 * </p>
	 */
	private void runNearMissScan(List<AstNode> tokenNodes, List<List<ConversionRule>> rulesByPhase,
			List<String> tokens) {
		List<ConversionRule> allRules = rulesByPhase.stream().flatMap(List::stream).toList();
		if (allRules.isEmpty()) {
			return;
		}
		Set<String> seen = new LinkedHashSet<>();
		// 「ルール数 × 全開始位置」の走査になるので、トークン列を一度だけ整数 ID に置き換えて比較を軽くする
		PatternMatcher.InternedTokens interned = new PatternMatcher.InternedTokens(tokens);

		for (ConversionRule rule : allRules) {
			int patternSize = rule.getFromTokens().size();
			if (patternSize < 2) {
				continue; // 1トークンルールはニアミス判定不可
			}
			for (int startIdx = 0; startIdx < tokens.size(); startIdx++) {
				int depth = patternMatcher.tryMatchGetDepth(rule, interned, startIdx);
				// ニアミス条件: 末尾1トークン手前まで一致 (depth == patternSize - 1)
				// かつ最低2トークン以上一致している
				if (depth < 2 || depth != patternSize - 1) {
					continue;
				}
				int lineNumber = startIdx < tokenNodes.size() ? tokenNodes.get(startIdx).getLine() : 0;
				String ruleSource = rule.getSourceFile();
				String ruleFrom = rule.getFromTokens().stream().map(t -> t.getValue()).collect(Collectors.joining(" "));
				// depth 位置のパターントークンが期待トークン
				ConversionToken patAtDepth = rule.getFromTokens().get(depth);
				String expectedToken = patAtDepth.isAbstractParam() || patAtDepth.isReceiverParam()
						? null
						: patAtDepth.getValue();
				String dedupKey = "nearmiss|" + lineNumber + "|" + startIdx + "|" + ruleSource + "|" + depth;
				if (seen.contains(dedupKey)) {
					continue;
				}
				seen.add(dedupKey);
				diagnosticCandidates.add(new DiagnosticCandidate(lineNumber, ruleSource, ruleFrom, "", "", "",
						"near_miss", depth, expectedToken, null));
			}
		}
	}

	/**
	 * マッチ範囲のトークンを置換テキスト 1 ノードで置き換えた新しいリストを返す（リスト Splice）。
	 *
	 * <p>
	 * 先頭マッチトークンの streamIndex・行・列を継承することで、 コメント復元とレポート行表示を維持する。
	 * </p>
	 */
	/**
	 * 置換 {@code [a, b)} → {@code newCount} 個（0 か 1）のトークンに合わせてキャッシュを更新し、次のパスで再マッチする開始位置を返す。
	 *
	 * <ul>
	 * <li>{@code s < a} で読んだ範囲が a に届かないもの: そのまま使う（読んだトークンが変わっていない）</li>
	 * <li>{@code s < a} で a 以降まで読んでいたもの: 再マッチ（関数の先頭から始まる試行でも対象になる）</li>
	 * <li>置換で生まれた位置と、置換直後の位置（RECEIVER が直前の 1 トークンを見るため）: 再マッチ</li>
	 * <li>それより後ろ: 位置をずらすだけ（試行は開始位置より前を、直前の 1 トークンしか見ない）</li>
	 * </ul>
	 */
	private static int[] updateCache(ArrayList<StartCache> cache, int a, int b, int newCount, int oldLen) {
		int removed = b - a;
		int delta = newCount - removed;
		int newLen = oldLen + delta;
		int[] buf = new int[a + newCount + 1];
		int n = 0;
		for (int s = 0; s < a; s++) {
			if (cache.get(s).hi >= a) {
				buf[n++] = s;
			}
		}
		for (int s = a; s < a + newCount; s++) {
			buf[n++] = s;
		}
		for (int i = b + 1; i < oldLen; i++) {
			StartCache c = cache.get(i);
			if (delta != 0 && !c.matches.isEmpty()) {
				List<MatchResult> moved = new ArrayList<>(c.matches.size());
				for (MatchResult m : c.matches) {
					moved.add(m.shifted(delta));
				}
				c.matches = moved;
			}
			// 末尾まで読んでいた（hi == oldLen）ものは、新しい末尾まで読んだことになる
			c.hi = c.hi >= oldLen ? newLen : c.hi + delta;
		}
		if (b < oldLen) {
			cache.set(b, new StartCache());
			buf[n++] = a + newCount;
		}
		cache.subList(a, b).clear();
		for (int k = 0; k < newCount; k++) {
			cache.add(a, new StartCache());
		}
		return java.util.Arrays.copyOf(buf, n);
	}

	/**
	 * {@code [start, end)} を展開結果の 1 ノード（空なら 0 ノード）に置き換える。先頭トークンの位置情報と id を引き継ぐ。
	 *
	 * <p>
	 * 置換のたびに新しいリストを作るとトークン数に比例する確保とコピーが毎回走るため、リストの中で範囲だけを差し替える。
	 * </p>
	 */
	private static void spliceInPlace(List<AstNode> tokenNodes, int start, int end, String expanded) {
		AstNode firstMatched = tokenNodes.get(start);
		AstNode replacement = expanded != null && !expanded.isEmpty()
				? AstNode.tokenNodeWithId(expanded, firstMatched.getLine(), firstMatched.getColumn(),
						firstMatched.getId(), firstMatched.getStreamIndex())
				: null;
		tokenNodes.subList(start, end).clear();
		if (replacement != null) {
			tokenNodes.add(start, replacement);
		}
	}

	/**
	 * マッチ選択戦略が曖昧マッチを報告するためのコンテキストを生成する。
	 */
	private static MatchSelectionContext createSelectionContext(List<TransformError> sink) {
		return (ambiguousMatches, contextTokens) -> {
			String msg = String.format("曖昧なマッチが %d 件見つかりました (変換を行いません): %s", ambiguousMatches.size(), contextTokens);
			LOGGER.error(msg);
			sink.add(new TransformError(TransformError.ErrorType.AMBIGUOUS_MATCH, msg, ambiguousMatches));
		};
	}

	/**
	 * トークンノード列とコメントマップからコード文字列を構築する。
	 *
	 * <p>
	 * 置換由来のトークン（streamIndex=-1）が連続する場合はスペースを挟まず連結する。 これにより {@code Math.Sin(x)} が
	 * {@code Math . Sin ( x )} ではなく正しく出力される。
	 * </p>
	 *
	 * <p>
	 * {@code <EOF>} トークンは出力に含めない（タスク3）。
	 * </p>
	 *
	 * <p>
	 * このメソッドは {@code CppToCSharpConverter} 等の外部クラスから呼び出し可能。
	 * </p>
	 */
	public String buildOutput(List<AstNode> tokenNodes, Map<Integer, List<String>> commentsBeforeToken) {
		if (commentsBeforeToken.isEmpty()) {
			return joinWithReplacementGrouping(tokenNodes);
		}

		StringBuilder sb = new StringBuilder();
		int i = 0;
		while (i < tokenNodes.size()) {
			AstNode node = tokenNodes.get(i);
			int streamIdx = node.getStreamIndex();
			if (streamIdx >= 0) {
				List<String> comments = commentsBeforeToken.get(streamIdx);
				if (comments != null) {
					for (String item : comments) {
						if (isNewlineToken(item) || isWhitespaceToken(item)) {
							sb.append(item);
						} else {
							if (sb.length() > 0 && !Character.isWhitespace(sb.charAt(sb.length() - 1)))
								sb.append(" ");
							sb.append(item);
						}
					}
				}
			}
			int groupEnd = findReplacementGroupEnd(tokenNodes, i);
			String groupText = joinTokenGroup(tokenNodes, i, groupEnd);
			if (!"<EOF>".equals(groupText)) {
				sb.append(groupText);
			}
			i = groupEnd;
		}
		return sb.toString();
	}

	/**
	 * 置換トークン（streamIndex=-1）の連続区間の終端を返す。 置換でないトークンの場合は自身のみ。
	 */
	private int findReplacementGroupEnd(List<AstNode> tokenNodes, int start) {
		if (tokenNodes.get(start).getStreamIndex() >= 0) {
			return start + 1;
		}
		int i = start + 1;
		while (i < tokenNodes.size() && tokenNodes.get(i).getStreamIndex() < 0) {
			i++;
		}
		return i;
	}

	private String joinTokenGroup(List<AstNode> tokenNodes, int start, int end) {
		if (end - start == 1) {
			return tokenNodes.get(start).getText();
		}
		StringBuilder sb = new StringBuilder();
		for (int i = start; i < end; i++) {
			sb.append(tokenNodes.get(i).getText());
		}
		return sb.toString();
	}

	/**
	 * トークンを、置換グループ単位で結合する。 置換由来の連続トークンはスペースなし、それ以外はスペース区切り。 {@code <EOF>}
	 * トークンは出力に含めない。
	 */
	private String joinWithReplacementGrouping(List<AstNode> tokenNodes) {
		StringBuilder sb = new StringBuilder();
		int i = 0;
		while (i < tokenNodes.size()) {
			int groupEnd = findReplacementGroupEnd(tokenNodes, i);
			String groupText = joinTokenGroup(tokenNodes, i, groupEnd);
			if (!"<EOF>".equals(groupText)) {
				if (sb.length() > 0)
					sb.append(" ");
				sb.append(groupText);
			}
			i = groupEnd;
		}
		return sb.toString();
	}

	/**
	 * 指定行のトークンを結合して行内容を構築する。
	 *
	 * @param tokenNodes
	 *            トークンノード列
	 * @param lineNum
	 *            行番号
	 * @param replaceStart
	 *            置換範囲（開始、-1 の場合は置換なし）
	 * @param replaceEnd
	 *            置換範囲（終了、exclusive）
	 * @param replacement
	 *            置換テキスト
	 * @return 行の文字列（スペース区切り）
	 */
	private static boolean isLineMonotone(List<AstNode> tokenNodes) {
		for (int i = 1; i < tokenNodes.size(); i++) {
			if (tokenNodes.get(i - 1).getLine() > tokenNodes.get(i).getLine()) {
				return false;
			}
		}
		return true;
	}

	/**
	 * 行番号が単調なトークン列で、{@code lineNum} 行目の最初のトークンの位置を二分探索で返す。
	 */
	private static int firstIndexOfLine(List<AstNode> tokenNodes, int lineNum) {
		int lo = 0;
		int hi = tokenNodes.size();
		while (lo < hi) {
			int mid = (lo + hi) >>> 1;
			if (tokenNodes.get(mid).getLine() < lineNum) {
				lo = mid + 1;
			} else {
				hi = mid;
			}
		}
		return lo;
	}

	private String buildLineContent(List<AstNode> tokenNodes, boolean linesMonotone, int lineNum, int replaceStart,
			int replaceEnd, String replacement) {
		List<String> parts = new ArrayList<>();
		// 行番号が単調なら該当行の範囲だけを見る（置換のたびに全トークンを走査しないため）。結果は全走査と同じ
		int i = linesMonotone ? firstIndexOfLine(tokenNodes, lineNum) : 0;
		while (i < tokenNodes.size()) {
			if (linesMonotone && tokenNodes.get(i).getLine() > lineNum) {
				break;
			}
			AstNode node = tokenNodes.get(i);
			if (node.getLine() != lineNum) {
				i++;
				continue;
			}
			if (replaceStart >= 0 && replaceStart <= i && i < replaceEnd) {
				if (i == replaceStart) {
					parts.add(replacement);
				}
				i++;
				continue;
			}
			String text = node.getText();
			if (!"<EOF>".equals(text)) {
				parts.add(text);
			}
			i++;
		}
		return String.join(" ", parts);
	}

	private static boolean isNewlineToken(String text) {
		return "\n".equals(text) || "\r\n".equals(text) || "\r".equals(text);
	}

	private static boolean endsWithWhitespace(StringBuilder sb) {
		if (sb.length() == 0)
			return false;
		char c = sb.charAt(sb.length() - 1);
		return c == ' ' || c == '\t' || c == '\n' || c == '\r';
	}

	private static boolean isWhitespaceToken(String text) {
		if (text == null || text.isEmpty())
			return false;
		for (int i = 0; i < text.length(); i++) {
			if (text.charAt(i) != ' ' && text.charAt(i) != '\t')
				return false;
		}
		return true;
	}

	/**
	 * 変換処理中に記録されたエラー情報のリストを返す。
	 *
	 * @return エラーリスト
	 */
	public List<TransformError> getErrors() {
		return List.copyOf(errors);
	}

	/**
	 * 適用した変換のログを時系列で返す。
	 *
	 * @return 適用ログ（レポート出力用）
	 */
	public List<AppliedTransform> getAppliedTransforms() {
		return List.copyOf(appliedTransforms);
	}

	/**
	 * 診断候補リストを返す。
	 *
	 * @return 診断候補（フィルタ無視再マッチで検出した要確認候補）
	 */
	public List<DiagnosticCandidate> getDiagnosticCandidates() {
		return List.copyOf(diagnosticCandidates);
	}

	/**
	 * 変換エラー情報を保持する内部クラス。
	 */
	public static final class TransformError {

		/** エラー種別 */
		public enum ErrorType {
			/** 真の曖昧マッチ（特異性が同等で2件以上のマッチ） */
			AMBIGUOUS_MATCH,
			/** パス上限到達（変換しきれずに打ち切り） */
			PASS_LIMIT_REACHED
		}

		private final ErrorType errorType;
		private final String message;
		private final List<MatchResult> relatedMatches;

		/**
		 * コンストラクタ。
		 *
		 * @param errorType
		 *            エラー種別
		 * @param message
		 *            エラーメッセージ
		 * @param relatedMatches
		 *            関連するマッチ結果
		 */
		public TransformError(ErrorType errorType, String message, List<MatchResult> relatedMatches) {
			this.errorType = errorType;
			this.message = message;
			this.relatedMatches = List.copyOf(relatedMatches);
		}

		/** エラー種別を返す */
		public ErrorType getErrorType() {
			return errorType;
		}

		/** エラーメッセージを返す */
		public String getMessage() {
			return message;
		}

		/** 関連マッチ結果を返す */
		public List<MatchResult> getRelatedMatches() {
			return relatedMatches;
		}

		@Override
		public String toString() {
			return String.format("TransformError{type=%s, msg='%s'}", errorType, message);
		}
	}
}
