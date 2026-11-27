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

import io.github.takahino.cpp2csharp.grammar.CPP14Lexer;
import io.github.takahino.cpp2csharp.grammar.CPP14Parser;
import io.github.takahino.cpp2csharp.rule.CollectingErrorListener;
import io.github.takahino.cpp2csharp.rule.LanguageLexerFactory;

import org.antlr.v4.runtime.BailErrorStrategy;
import org.antlr.v4.runtime.CharStream;
import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.CommonTokenStream;
import org.antlr.v4.runtime.Lexer;
import org.antlr.v4.runtime.atn.PredictionMode;
import org.antlr.v4.runtime.misc.ParseCancellationException;
import org.antlr.v4.runtime.tree.ParseTree;

/**
 * CPP14Lexer / CPP14Parser インスタンスの生成を集約するファクトリ。
 *
 * <p>
 * 構文エラー時に {@link org.antlr.v4.runtime.misc.ParseCancellationException} を投げる
 * {@link BailErrorStrategy} を標準構成とする。
 * </p>
 */
public final class CppParserFactory {

	private CppParserFactory() {
		throw new AssertionError("utility class");
	}

	/**
	 * LanguageLexerFactory として CPP14Lexer を生成するファクトリインスタンスを返す。
	 *
	 * @return CPP14Lexer を生成する LanguageLexerFactory
	 */
	public static LanguageLexerFactory asLexerFactory() {
		return input -> new CPP14Lexer(input);
	}

	/**
	 * 文字列をレキシングして fill 済みの {@link CommonTokenStream} を返す。
	 *
	 * @param expr
	 *            レキシング対象の C++ 式文字列
	 * @return 全トークンを読み込み済みのトークンストリーム
	 */
	static CommonTokenStream lex(String expr) {
		CPP14Lexer lexer = new CPP14Lexer(CharStreams.fromString(expr));
		CommonTokenStream stream = new CommonTokenStream(lexer);
		stream.fill();
		return stream;
	}

	/**
	 * トークンストリームから BailErrorStrategy 付きパーサを生成する。 ストリームは先頭（position 0）にシークしてから Parser
	 * に渡す。
	 *
	 * @param tokenStream
	 *            fill 済みのトークンストリーム
	 * @return 設定済みの {@link CPP14Parser}
	 */
	/**
	 * translationUnit のパース結果。{@code errors} は lexer と parser の構文エラー（発生順）。
	 */
	public record ParsedTranslationUnit(CommonTokenStream tokenStream, CPP14Parser parser, ParseTree tree,
			CollectingErrorListener errors) {
	}

	/**
	 * C++ ソースを translationUnit としてパースする（SLL → LL の 2 段階）。
	 *
	 * <p>
	 * <strong>なぜ 2 段階か</strong>: LL 予測は全文脈を見るため遅い。まず高速な SLL 予測 + {@link BailErrorStrategy}
	 * で試し、構文エラーなく通れば LL と同じ木が得られる（ANTLR の性質）。SLL で失敗した場合と lexer がエラーを出した場合は、
	 * lexer から作り直して従来どおり LL 予測・既定のエラー回復でパースし直す。lexer から作り直すのは、lexer と parser
	 * のエラーが報告される順序まで従来と同じにするため。
	 * </p>
	 */
	public static ParsedTranslationUnit parseTranslationUnit(String source) {
		CPP14Lexer sllLexer = new CPP14Lexer(CharStreams.fromString(source));
		CollectingErrorListener sllErrors = new CollectingErrorListener();
		sllLexer.removeErrorListeners();
		sllLexer.addErrorListener(sllErrors);
		CommonTokenStream sllTokens = new CommonTokenStream(sllLexer);
		CPP14Parser sllParser = new CPP14Parser(sllTokens);
		sllParser.removeErrorListeners();
		sllParser.setErrorHandler(new BailErrorStrategy());
		sllParser.getInterpreter().setPredictionMode(PredictionMode.SLL);
		try {
			ParseTree tree = sllParser.translationUnit();
			if (!sllErrors.hasErrors()) {
				return new ParsedTranslationUnit(sllTokens, sllParser, tree, sllErrors);
			}
		} catch (ParseCancellationException e) {
			// SLL で構文エラー: 下で LL によりやり直す
		}

		CPP14Lexer lexer = new CPP14Lexer(CharStreams.fromString(source));
		CommonTokenStream tokenStream = new CommonTokenStream(lexer);
		CPP14Parser parser = new CPP14Parser(tokenStream);
		CollectingErrorListener errorListener = new CollectingErrorListener();
		parser.removeErrorListeners();
		parser.addErrorListener(errorListener);
		lexer.removeErrorListeners();
		lexer.addErrorListener(errorListener);
		ParseTree tree = parser.translationUnit();
		return new ParsedTranslationUnit(tokenStream, parser, tree, errorListener);
	}

	static CPP14Parser createParser(CommonTokenStream tokenStream) {
		tokenStream.seek(0);
		CPP14Parser parser = new CPP14Parser(tokenStream);
		parser.removeErrorListeners();
		parser.setErrorHandler(new BailErrorStrategy());
		return parser;
	}
}
