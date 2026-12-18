import Foundation

enum XlsxCell {
    case text(String)
    case number(Decimal)
}

struct XlsxSheet {
    var name: String
    var header: [String]
    var rows: [[XlsxCell]]
}

/// A tiny .xlsx writer. An .xlsx file is a zip of XML files; this writes the zip without compression
/// so it needs no extra library. Text is stored inline and numbers stay numbers so Excel can sum them.
enum XlsxWriter {
    static let mime = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"

    private static let head = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
    private static let ns = "http://schemas.openxmlformats.org/spreadsheetml/2006/main"
    private static let rel = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"

    private static func esc(_ s: String) -> String {
        s.replacingOccurrences(of: "&", with: "&amp;")
            .replacingOccurrences(of: "<", with: "&lt;")
            .replacingOccurrences(of: ">", with: "&gt;")
            .replacingOccurrences(of: "\"", with: "&quot;")
    }

    private static func column(_ i: Int) -> String { String(UnicodeScalar(UInt8(65 + i))) }

    private static func safeName(_ n: String) -> String {
        let bad = CharacterSet(charactersIn: "\\/?*[]:")
        return String(n.unicodeScalars.map { bad.contains($0) ? " " : Character($0) }.prefix(31))
    }

    private static func sheetXml(_ s: XlsxSheet) -> String {
        var x = head + "<worksheet xmlns=\"\(ns)\">"
        x += "<sheetViews><sheetView workbookViewId=\"0\"><pane ySplit=\"1\" topLeftCell=\"A2\" activePane=\"bottomLeft\" state=\"frozen\"/></sheetView></sheetViews>"
        x += "<cols><col min=\"1\" max=\"\(s.header.count)\" width=\"20\" customWidth=\"1\"/></cols><sheetData>"
        x += "<row r=\"1\">"
        for (i, h) in s.header.enumerated() {
            x += "<c r=\"\(column(i))1\" t=\"inlineStr\" s=\"1\"><is><t>\(esc(h))</t></is></c>"
        }
        x += "</row>"
        for (r, row) in s.rows.enumerated() {
            let n = r + 2
            x += "<row r=\"\(n)\">"
            for (i, cell) in row.enumerated() {
                let ref = "\(column(i))\(n)"
                switch cell {
                case .number(let d):
                    x += "<c r=\"\(ref)\"><v>\(NSDecimalNumber(decimal: d).stringValue)</v></c>"
                case .text(let t):
                    x += "<c r=\"\(ref)\" t=\"inlineStr\"><is><t xml:space=\"preserve\">\(esc(t))</t></is></c>"
                }
            }
            x += "</row>"
        }
        return x + "</sheetData></worksheet>"
    }

    /// The finished .xlsx file as bytes.
    static func build(_ sheets: [XlsxSheet]) -> Data {
        var zip = ZipStore()

        var types = head + "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">"
        types += "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>"
        types += "<Default Extension=\"xml\" ContentType=\"application/xml\"/>"
        types += "<Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>"
        types += "<Override PartName=\"/xl/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml\"/>"
        for i in sheets.indices {
            types += "<Override PartName=\"/xl/worksheets/sheet\(i + 1).xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>"
        }
        types += "</Types>"
        zip.add("[Content_Types].xml", types)

        zip.add("_rels/.rels", head + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\"><Relationship Id=\"rId1\" Type=\"\(rel)/officeDocument\" Target=\"xl/workbook.xml\"/></Relationships>")

        var wb = head + "<workbook xmlns=\"\(ns)\" xmlns:r=\"\(rel)\"><sheets>"
        for (i, s) in sheets.enumerated() {
            wb += "<sheet name=\"\(esc(safeName(s.name)))\" sheetId=\"\(i + 1)\" r:id=\"rId\(i + 1)\"/>"
        }
        zip.add("xl/workbook.xml", wb + "</sheets></workbook>")

        var rels = head + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
        for i in sheets.indices {
            rels += "<Relationship Id=\"rId\(i + 1)\" Type=\"\(rel)/worksheet\" Target=\"worksheets/sheet\(i + 1).xml\"/>"
        }
        rels += "<Relationship Id=\"rId\(sheets.count + 1)\" Type=\"\(rel)/styles\" Target=\"styles.xml\"/></Relationships>"
        zip.add("xl/_rels/workbook.xml.rels", rels)

        zip.add("xl/styles.xml", head + "<styleSheet xmlns=\"\(ns)\">"
            + "<fonts count=\"2\"><font><sz val=\"11\"/><name val=\"Calibri\"/></font><font><b/><sz val=\"11\"/><name val=\"Calibri\"/></font></fonts>"
            + "<fills count=\"2\"><fill><patternFill patternType=\"none\"/></fill><fill><patternFill patternType=\"gray125\"/></fill></fills>"
            + "<borders count=\"1\"><border><left/><right/><top/><bottom/><diagonal/></border></borders>"
            + "<cellStyleXfs count=\"1\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\"/></cellStyleXfs>"
            + "<cellXfs count=\"2\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\"/>"
            + "<xf numFmtId=\"0\" fontId=\"1\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyFont=\"1\"/></cellXfs></styleSheet>")

        for (i, s) in sheets.enumerated() {
            zip.add("xl/worksheets/sheet\(i + 1).xml", sheetXml(s))
        }
        return zip.finish()
    }
}

/// A zip file where every entry is stored as-is (no compression).
struct ZipStore {
    private struct Entry { var name: [UInt8]; var crc: UInt32; var size: UInt32; var offset: UInt32 }
    private var body = Data()
    private var entries: [Entry] = []

    private static let table: [UInt32] = (0..<256).map { n -> UInt32 in
        var c = UInt32(n)
        for _ in 0..<8 { c = (c & 1) != 0 ? (0xEDB88320 ^ (c >> 1)) : (c >> 1) }
        return c
    }

    static func crc32(_ bytes: [UInt8]) -> UInt32 {
        var c: UInt32 = 0xFFFFFFFF
        for b in bytes { c = table[Int((c ^ UInt32(b)) & 0xFF)] ^ (c >> 8) }
        return c ^ 0xFFFFFFFF
    }

    private static func le16(_ v: UInt16) -> [UInt8] { [UInt8(v & 0xFF), UInt8(v >> 8)] }
    private static func le32(_ v: UInt32) -> [UInt8] { [UInt8(v & 0xFF), UInt8((v >> 8) & 0xFF), UInt8((v >> 16) & 0xFF), UInt8(v >> 24)] }

    mutating func add(_ name: String, _ text: String) {
        let data = Array(text.utf8)
        let nameBytes = Array(name.utf8)
        let crc = ZipStore.crc32(data)
        let entry = Entry(name: nameBytes, crc: crc, size: UInt32(data.count), offset: UInt32(body.count))
        var header: [UInt8] = []
        header += ZipStore.le32(0x04034B50)          // local file header
        header += ZipStore.le16(20)                  // version needed
        header += ZipStore.le16(0x0800)              // flags: UTF-8 names
        header += ZipStore.le16(0)                   // method: stored
        header += ZipStore.le16(0) + ZipStore.le16(0x21) // time, date (1980-01-01)
        header += ZipStore.le32(crc)
        header += ZipStore.le32(entry.size) + ZipStore.le32(entry.size)
        header += ZipStore.le16(UInt16(nameBytes.count)) + ZipStore.le16(0)
        body.append(contentsOf: header)
        body.append(contentsOf: nameBytes)
        body.append(contentsOf: data)
        entries.append(entry)
    }

    func finish() -> Data {
        var out = body
        let directoryStart = UInt32(out.count)
        var directory: [UInt8] = []
        for e in entries {
            directory += ZipStore.le32(0x02014B50)   // central directory header
            directory += ZipStore.le16(20) + ZipStore.le16(20)
            directory += ZipStore.le16(0x0800) + ZipStore.le16(0)
            directory += ZipStore.le16(0) + ZipStore.le16(0x21)
            directory += ZipStore.le32(e.crc) + ZipStore.le32(e.size) + ZipStore.le32(e.size)
            directory += ZipStore.le16(UInt16(e.name.count))
            directory += ZipStore.le16(0) + ZipStore.le16(0)   // extra, comment
            directory += ZipStore.le16(0) + ZipStore.le16(0)   // disk, internal attrs
            directory += ZipStore.le32(0)                       // external attrs
            directory += ZipStore.le32(e.offset)
            directory += e.name
        }
        out.append(contentsOf: directory)
        var end: [UInt8] = []
        end += ZipStore.le32(0x06054B50)             // end of central directory
        end += ZipStore.le16(0) + ZipStore.le16(0)
        end += ZipStore.le16(UInt16(entries.count)) + ZipStore.le16(UInt16(entries.count))
        end += ZipStore.le32(UInt32(directory.count)) + ZipStore.le32(directoryStart)
        end += ZipStore.le16(0)
        out.append(contentsOf: end)
        return out
    }
}
