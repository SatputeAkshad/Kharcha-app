import XCTest
@testable import Kharcha

final class KharchaTests: XCTestCase {
    func testCrc32KnownValue() {
        // The standard check value for CRC-32.
        XCTAssertEqual(ZipStore.crc32(Array("123456789".utf8)), 0xCBF43926)
    }

    func testWorkbookIsAWellFormedZip() {
        let data = XlsxWriter.build([XlsxSheet(name: "A", header: ["x"], rows: [[.number(1)], [.text("a & b")]])])
        XCTAssertEqual(Array(data.prefix(4)), [0x50, 0x4B, 0x03, 0x04])          // local file header
        XCTAssertEqual(Array(data.suffix(22).prefix(4)), [0x50, 0x4B, 0x05, 0x06]) // end of central directory
    }

    func testMoneyParsingAndFormatting() {
        XCTAssertEqual(Money.parsePaise("125.5"), 12_550)
        XCTAssertEqual(Money.parsePaise("5."), 500)
        XCTAssertEqual(Money.parsePaise(""), 0)
        XCTAssertEqual(Money.rupees(12_500_000), "₹1,25,000")
        XCTAssertEqual(Money.groupedInput("1234."), "1,234.")
    }

    func testSnapshotIgnoresLentMoneyAndAdjustments() {
        let now = Date()
        var d = KharchaData()
        d.txns = [
            Txn(id: 1, paise: 5_000_000, category: "Salary", note: "", ts: now),
            Txn(id: 2, paise: -42_000, category: "Food", note: "", ts: now),
            Txn(id: 3, paise: -150_000, category: "Lent", note: "Rahul", ts: now),
            Txn(id: 4, paise: -10_000, category: "Adjust", note: "", ts: now),
        ]
        d.loans = [Loan(id: 1, name: "Rahul", paise: 150_000, createdTs: now, dueTs: nil, settledTs: nil)]
        let s = Snapshot.make(from: d, now: now)
        XCTAssertEqual(s.balance, 5_000_000 - 42_000 - 150_000 - 10_000)
        XCTAssertEqual(s.today, 42_000)       // only the Food entry counts as spending
        XCTAssertEqual(s.owed, 150_000)
        XCTAssertEqual(s.owedCount, 1)
    }
}
