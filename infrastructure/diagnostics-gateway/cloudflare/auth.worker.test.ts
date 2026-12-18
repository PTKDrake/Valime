import { describe, expect, it } from "vitest";
import { rateLimitSubject } from "./auth";

describe("rateLimitSubject", () => {
  it("keeps an IPv4 address as it is", () => {
    expect(rateLimitSubject("203.0.113.7")).toBe("203.0.113.7");
  });

  it("counts every address in one IPv6 /64 as the same client", () => {
    const a = rateLimitSubject("2001:db8:1:2:aaaa:bbbb:cccc:dddd");
    const b = rateLimitSubject("2001:db8:1:2::1");
    expect(a).toBe("2001:db8:1:2::/64");
    expect(b).toBe(a);
    expect(rateLimitSubject("2001:db8:1:3::1")).not.toBe(a);
  });

  it("expands a compressed prefix before cutting it", () => {
    expect(rateLimitSubject("2001:db8::1")).toBe("2001:db8:0:0::/64");
    expect(rateLimitSubject("::1")).toBe("0:0:0:0::/64");
  });
});
