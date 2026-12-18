import SwiftUI
import UniformTypeIdentifiers

/// The Excel file, handed to the system "Save to Files" sheet.
struct XlsxDocument: FileDocument {
    static var readableContentTypes: [UTType] { [UTType(filenameExtension: "xlsx") ?? .data] }
    var data: Data

    init(data: Data) { self.data = data }
    init(configuration: ReadConfiguration) throws { data = configuration.file.regularFileContents ?? Data() }
    func fileWrapper(configuration: WriteConfiguration) throws -> FileWrapper { FileWrapper(regularFileWithContents: data) }
}

struct ReportView: View {
    @EnvironmentObject var store: Store
    @State private var period: Period = .month
    @State private var exporting = false
    @State private var document = XlsxDocument(data: Data())

    var body: some View {
        let cur = Report.summarize(store.txns, period, offset: 0)
        let cats = Report.byCategory(store.txns, period, offset: 0)
        let past = (1...6).map { Report.summarize(store.txns, period, offset: $0) }
        let maxCat = Double(cats.first?.paise ?? 1)
        let spentString = Money.rupees(cur.spent)

        ScrollView {
            VStack(alignment: .leading, spacing: 18) {
                Heading("Reports", KType.title)

                HStack(spacing: 0) {
                    ForEach(Period.allCases) { p in
                        let on = p == period
                        Button { period = p } label: {
                            Mono(p.rawValue, KType.body, color: on ? KColor.ink : KColor.cream, bold: true)
                                .frame(maxWidth: .infinity).frame(height: 48)
                                .background(on ? KColor.cream : KColor.ink)
                        }
                        .buttonStyle(.plain)
                    }
                }
                .overlay(Rectangle().strokeBorder(KColor.cream, lineWidth: 3))

                VStack(alignment: .leading, spacing: 10) {
                    Mono(cur.label, KType.small, color: KColor.muted, bold: true)
                    Heading(spentString, spentString.count > 9 ? 28 : 36)
                    Mono("spent", KType.small, color: KColor.muted)
                    HStack {
                        Mono("Income", KType.body, color: KColor.muted)
                        Spacer()
                        Mono("+" + Money.rupeesAbs(cur.income), KType.body, color: KColor.income, bold: true)
                    }.padding(.top, 4)
                    HStack {
                        Mono("Net", KType.body, color: KColor.muted)
                        Spacer()
                        Mono((cur.net < 0 ? "−" : "+") + Money.rupeesAbs(cur.net), KType.body,
                             color: cur.net < 0 ? KColor.expense : KColor.income, bold: true)
                    }
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(18)
                .nb(KColor.card, shadow: KColor.accent, off: 6)
                .padding(.trailing, 6).padding(.bottom, 6)

                Heading("Where it went", KType.section)
                if cats.isEmpty { Mono("No spending in this period yet.", KType.body, color: KColor.muted) }
                ForEach(cats, id: \.name) { c in
                    VStack(spacing: 6) {
                        HStack {
                            Mono(c.name, KType.body, bold: true)
                            Spacer()
                            Mono(Money.rupeesAbs(c.paise), KType.body, bold: true)
                        }
                        GeometryReader { geo in
                            ZStack(alignment: .leading) {
                                Rectangle().strokeBorder(KColor.cream, lineWidth: 2)
                                Rectangle().fill(KColor.accent).frame(width: geo.size.width * Double(c.paise) / maxCat)
                            }
                        }
                        .frame(height: 12)
                    }
                }

                Heading("Earlier", KType.section)
                VStack(spacing: 0) {
                    ForEach(past) { s in
                        HStack {
                            Mono(s.label, KType.body, color: KColor.muted)
                            Spacer()
                            Mono(Money.rupeesAbs(s.spent), KType.body, bold: true)
                        }
                        .padding(.vertical, 8)
                        Divider2()
                    }
                }

                VStack(alignment: .leading, spacing: 10) {
                    NbButton("Export to Excel") {
                        let sheets = Exporter.sheets(txns: store.txns, loans: store.loans)
                        document = XlsxDocument(data: XlsxWriter.build(sheets))
                        exporting = true
                    }
                    Mono("Saves an .xlsx file with every entry, weekly, monthly and yearly totals, category totals, and who owes you.",
                         KType.small, color: KColor.muted)
                }
            }
            .padding(.horizontal, 20).padding(.top, 20).padding(.bottom, 24)
        }
        .fileExporter(
            isPresented: $exporting,
            document: document,
            contentType: UTType(filenameExtension: "xlsx") ?? .data,
            defaultFilename: "Kharcha-" + Dates.file.string(from: Date())
        ) { _ in }
    }
}
